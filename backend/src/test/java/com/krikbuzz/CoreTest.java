package com.krikbuzz;

import com.krikbuzz.core.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CoreTest {
    @Test
    void scoreboardIsCorrectToTheBall() {
        for (int seed = 0; seed < 50; seed++) {
            MatchState state = new MatchState();
            Random random = new Random(seed);
            int runs = 0, legal = 0;
            Ball previous = null;
            for (int i = 0; i < 600; i++) {
                Ball b = state.next(random);
                if (previous == null || previous.innings() != b.innings() || previous.game() != b.game()) {
                    runs = 0;
                    legal = 0;
                }
                runs += b.runsOnBall();
                if (b.legal()) legal++;
                assertEquals(runs, b.totalRuns());
                assertEquals(legal, b.legalBalls());
                assertTrue(b.totalWickets() <= 10 && b.legalBalls() <= 120);
                state.apply(b);
                previous = b;
            }
        }
    }

    @Test
    void predictionPoints() {
        assertEquals(10, Scoring.points("0-5", 5));
        assertEquals(3, Scoring.points("0-5", 6));
        assertEquals(0, Scoring.points("0-5", 11));
    }

    @Test
    void rateLimitIsFivePerTenSeconds() {
        RateLimiter limiter = new RateLimiter(5, 10_000);
        for (int i = 0; i < 5; i++) assertTrue(limiter.allow(1, i));
        assertFalse(limiter.allow(1, 9));
        assertTrue(limiter.allow(1, 10_000));
    }

    @Test
    void tamperedOrExpiredTokensAreRejected() {
        Tokens tokens = new Tokens("secret");
        String token = tokens.create(7, 1000);
        assertEquals(7, tokens.verify(token, 0).orElseThrow());
        assertTrue(tokens.verify(token, 2000).isEmpty());
        assertTrue(tokens.verify(token + "x", 0).isEmpty());
    }

    @Test
    void askRefusesWhatTheDataCannotAnswer() {
        assertEquals(Answers.Intent.UNKNOWN, Answers.classify("Who will win?"));
        assertEquals(Answers.Intent.UNKNOWN, Answers.classify("Top scorer in the 2019 World Cup?"));
        assertEquals(Answers.Intent.TOP_SCORER, Answers.classify("who is the top scorer?"));
    }

    @Test
    void commentaryWithInventedNumbersIsRejected() {
        assertFalse(Commentary.grounded("That is his 50!", "Score now 24/1."));
    }
}
