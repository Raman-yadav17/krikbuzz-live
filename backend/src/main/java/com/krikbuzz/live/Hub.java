package com.krikbuzz.live;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.core.Ball;
import com.krikbuzz.data.Store;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket fan-out. Each fan has a queue and its own sender thread, so one slow
 * phone never delays anyone else.
 *
 * No gap on reconnect: a fan is registered for live messages FIRST, then the missed
 * balls are read from the database. Balls are saved before they are broadcast, so
 * every ball is in the query result, in the queue, or both. Duplicates are skipped by seq.
 */
@Component
public class Hub extends TextWebSocketHandler {
    private record Message(long seq, String json) {}   // seq is 0 for anything that is not a ball

    private final class Client {
        final WebSocketSession session;
        final String matchId;
        final ArrayBlockingQueue<Message> queue = new ArrayBlockingQueue<>(500);
        Thread sender;

        Client(WebSocketSession session, String matchId) {
            this.session = session;
            this.matchId = matchId;
        }

        void run(long since) {
            try {
                long sent = since;
                for (Ball b : store.ballsSince(matchId, since)) {
                    send(toJson(Views.ball(matchId, b)));
                    sent = b.seq();
                }
                while (session.isOpen()) {
                    Message m = queue.take();
                    if (m.seq() != 0) {
                        if (m.seq() <= sent) continue;
                        sent = m.seq();
                    }
                    send(m.json());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                close();
            }
        }

        private void send(String json) throws IOException { session.sendMessage(new TextMessage(json)); }

        void close() {
            try {
                session.close(CloseStatus.SESSION_NOT_RELIABLE);
            } catch (IOException ignored) {
                // already gone
            }
        }
    }

    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final ObjectMapper json = new ObjectMapper();
    private final Store store;

    public Hub(Store store) { this.store = store; }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        var params = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams();
        String matchId = params.getFirst("matchId");
        long since;
        try {
            since = Long.parseLong(params.getFirst("since") == null ? "0" : params.getFirst("since"));
        } catch (NumberFormatException e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        if (!MatchService.MATCH_ID.equals(matchId)) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        Client client = new Client(session, matchId);
        clients.put(session.getId(), client);
        client.sender = Thread.ofPlatform().daemon().start(() -> client.run(since));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Client client = clients.remove(session.getId());
        if (client != null && client.sender != null) client.sender.interrupt();
    }

    public boolean hasFans() { return !clients.isEmpty(); }

    public void broadcast(String matchId, long seq, Map<String, Object> payload) {
        Message message = new Message(seq, toJson(payload));
        for (Client c : clients.values()) {
            // A full queue means the phone cannot keep up: drop it, it reconnects with its last seq.
            if (c.matchId.equals(matchId) && !c.queue.offer(message)) c.close();
        }
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
