package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.krikbuzz.core.Moderation;

class ModerationTest {
    @Test
    void blocksAbuseWithoutAi() {
        assertTrue(Moderation.obviouslyAbusive("You are an IDIOT"));
        assertTrue(Moderation.obviouslyAbusive("behenchod"));
        assertTrue(Moderation.obviouslyAbusive("teri maa ki chut"));
    }

    @Test
    void allowsNormalCricketChat() {
        assertFalse(Moderation.obviouslyAbusive("What a shot by Verma!"));
    }
}