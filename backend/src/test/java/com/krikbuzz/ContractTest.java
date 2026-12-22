package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.MatchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Checks the required contract against an in-memory database. The timer is effectively off. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "app.tick-ms=3600000", "app.llm.key="})
@AutoConfigureMockMvc
class ContractTest {
    @Autowired MockMvc mvc;
    @Autowired MatchService matches;
    @LocalServerPort int port;
    private final ObjectMapper json = new ObjectMapper();

    private String signup(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secret123\",\"name\":\"Fan\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    private void send(String path, String token, String body, int expected) throws Exception {
        mvc.perform(post(path).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expected));
    }

    @Test
    void health() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void fansCannotSimulate() throws Exception {
        send("/api/matches/demo/simulate", signup("a@test.com"), "{}", 403);
        mvc.perform(post("/api/matches/demo/simulate")).andExpect(status().isUnauthorized());
    }

    @Test
    void onePredictionPerOver() throws Exception {
        String token = signup("b@test.com");
        matches.tick();
        JsonNode next = json.valueToTree(matches.summary().get("next"));
        String body = "{\"innings\":" + next.get("innings") + ",\"over\":" + next.get("over") + ",\"bucket\":\"6-10\"}";
        send("/api/matches/demo/predictions", token, body, 200);
        send("/api/matches/demo/predictions", token, body, 409);
    }

    @Test
    void abuseIsBlockedAndChatIsRateLimited() throws Exception {
        String token = signup("c@test.com");
        send("/api/matches/demo/chat", token, "{\"text\":\"you idiot\"}", 422);
        for (int i = 0; i < 4; i++) send("/api/matches/demo/chat", token, "{\"text\":\"nice shot\"}", 200);
        send("/api/matches/demo/chat", token, "{\"text\":\"nice shot\"}", 429);
    }

    @Test
    void reconnectReplaysMissedBallsInOrderThenGoesLive() throws Exception {
        long first = matches.tick().seq();
        matches.tick();
        var received = new LinkedBlockingQueue<JsonNode>();
        WebSocketSession session = new StandardWebSocketClient().execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession s, TextMessage m) throws Exception {
                JsonNode node = json.readTree(m.getPayload());
                if ("ball".equals(node.get("type").asText())) received.add(node);
            }
        }, "ws://localhost:" + port + "/ws?matchId=demo&since=" + first).get(5, TimeUnit.SECONDS);
        assertEquals(first + 1, received.poll(5, TimeUnit.SECONDS).get("seq").asLong());
        matches.tick();
        assertEquals(first + 2, received.poll(1, TimeUnit.SECONDS).get("seq").asLong());
        session.close();
    }
}
