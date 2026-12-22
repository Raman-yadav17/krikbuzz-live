package com.krikbuzz.live;

import com.krikbuzz.core.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** The JSON shape of a ball, shared by the REST API and the WebSocket. */
public final class Views {
    public static Map<String, Object> ball(String matchId, Ball b) {
        Map<String, Object> score = new LinkedHashMap<>();
        score.put("battingTeam", Teams.batting(b.innings()));
        score.put("runs", b.totalRuns());
        score.put("wickets", b.totalWickets());
        score.put("overs", Scoring.overs(b.legalBalls()));
        score.put("runRate", Scoring.runRate(b.totalRuns(), b.legalBalls()));
        score.put("target", b.target() == 0 ? null : b.target());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "ball");
        m.put("seq", b.seq());
        m.put("matchId", matchId);
        m.put("game", b.game());
        m.put("innings", b.innings());
        m.put("over", b.over());
        m.put("ball", b.ballNo());
        m.put("runs", b.runs());
        m.put("extra", b.extra());
        m.put("extraRuns", b.extraRuns());
        m.put("wicket", b.wicket());
        m.put("batter", b.batter());
        m.put("nonStriker", b.nonStriker());
        m.put("bowler", b.bowler());
        m.put("score", score);
        m.put("commentary", b.commentary());
        return m;
    }

    private Views() {}
}
