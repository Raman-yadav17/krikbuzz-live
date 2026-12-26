package com.krikbuzz.live;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.krikbuzz.ai.Llm;
import com.krikbuzz.core.Ball;
import com.krikbuzz.core.Commentary;
import com.krikbuzz.core.MatchState;
import com.krikbuzz.core.OverId;
import com.krikbuzz.core.Scoring;
import com.krikbuzz.core.Teams;
import com.krikbuzz.data.Store;

import jakarta.annotation.PostConstruct;

/** The simulator and everything that happens when a ball is bowled. */
@Service
public class MatchService {
    public static final String MATCH_ID = "demo";
    private static final int GAMES_KEPT = 20;

    private final Store store;
    private final Hub hub;
    private final Llm llm;
    private MatchState state = new MatchState();
    private final Random random = new Random();
    /** One background thread; if the LLM falls behind, the oldest waiting ball keeps its template line. */
    private final ExecutorService commentator = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(5), new ThreadPoolExecutor.DiscardOldestPolicy());

    public MatchService(Store store, Hub hub, Llm llm) {
        this.store = store;
        this.hub = hub;
        this.llm = llm;
    }

    /** After a restart, rebuild the current innings from the stored balls. */
    @PostConstruct
    synchronized void restore() {
        state = new MatchState();
        store.lastBall(MATCH_ID).ifPresent(last -> store.gameBalls(MATCH_ID, last.game()).stream()
                .filter(b -> b.innings() == last.innings()).forEach(state::apply));
    }

    @Scheduled(fixedRateString = "${app.tick-ms}", initialDelayString = "${app.tick-ms}")
    public void scheduledTick() { tick(); }

    public synchronized Ball tick() {
        Ball raw = state.next(random);
        // Save the template line with the ball, so every ball always has commentary.
        Ball ball = new Ball(raw.seq(), raw.game(), raw.innings(), raw.over(), raw.ballNo(), raw.runs(), raw.extra(),
                raw.extraRuns(), raw.wicket(), raw.batter(), raw.nonStriker(), raw.bowler(), raw.totalRuns(),
                raw.totalWickets(), raw.legalBalls(), raw.target(), Commentary.template(raw));
        try {
            store.saveBall(MATCH_ID, ball);
        } catch (DuplicateKeyException e) {
            restore();   // another server (during a redeploy) used this seq: reload and carry on
            throw e;
        }
        state.apply(ball);

        Map<String, Object> view = Views.ball(MATCH_ID, ball);
        view.put("next", state.upcoming());
        hub.broadcast(MATCH_ID, ball.seq(), view);

        if (MatchState.endsOver(ball)) scoreOver(ball);
        if (ball.innings() == 1 && ball.over() == 1 && ball.ballNo() == 1) {
            store.deleteGamesUpTo(MATCH_ID, ball.game() - GAMES_KEPT);
        }
        // Only spend LLM quota when somebody is watching.
        if (hub.hasFans()) commentator.execute(() -> improveCommentary(ball));
        return ball;
    }

    private void improveCommentary(Ball ball) {
        String facts = Commentary.facts(ball);
        llm.ask("You are a cricket commentator. Write ONE short lively line about this ball. Use only the facts "
                        + "given. Do not add any number, record, name or history that is not in them.", facts)
                .filter(line -> Commentary.grounded(line, facts))
                .ifPresent(line -> {
                    store.saveCommentary(MATCH_ID, ball.seq(), line);
                    hub.broadcast(MATCH_ID, 0, Map.of("type", "commentary", "seq", ball.seq(), "text", line));
                });
    }

    private void scoreOver(Ball ball) {
        OverId over = new OverId(ball.game(), ball.innings(), ball.over());
        int runs = store.gameBalls(MATCH_ID, ball.game()).stream()
                .filter(b -> b.innings() == ball.innings() && b.over() == ball.over())
                .mapToInt(Ball::runsOnBall).sum();
        for (Map<String, Object> p : store.predictionsFor(MATCH_ID, over)) {
            store.setPoints(((Number) p.get("user_id")).longValue(), MATCH_ID, over,
                    Scoring.points((String) p.get("bucket"), runs));
        }
        hub.broadcast(MATCH_ID, 0, Map.of("type", "leaderboard", "leaderboard", store.leaderboard(MATCH_ID)));
    }

    public enum PredictResult { SAVED, LOCKED }

    /** synchronized with tick(), so an over cannot start between the check and the insert. */
    public synchronized PredictResult predict(long userId, int innings, int over, String bucket) {
        OverId open = state.upcoming();
        if (open.innings() != innings || open.over() != over) return PredictResult.LOCKED;
        store.savePrediction(userId, MATCH_ID, open, bucket);
        return PredictResult.SAVED;
    }

    public synchronized Map<String, Object> summary() {
        Ball last = state.last();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", MATCH_ID);
        m.put("title", Teams.A + " vs " + Teams.B);
        m.put("status", "live");
        m.put("lastSeq", last == null ? 0 : last.seq());
        m.put("score", last == null ? null : Views.ball(MATCH_ID, last).get("score"));
        m.put("next", state.upcoming());
        return m;
    }

    public List<Ball> currentGame() {
        return store.lastBall(MATCH_ID).map(b -> store.gameBalls(MATCH_ID, b.game())).orElse(List.of());
    }
}
