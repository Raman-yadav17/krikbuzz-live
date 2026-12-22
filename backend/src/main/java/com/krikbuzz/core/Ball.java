package com.krikbuzz.core;

/**
 * One delivery. It also carries the score AFTER this ball, so a client can
 * draw a correct scoreboard from the latest ball alone.
 * extra is null (legal ball), "wide" or "noball". target is 0 in innings 1.
 */
public record Ball(long seq, int game, int innings, int over, int ballNo,
                   int runs, String extra, int extraRuns, boolean wicket,
                   String batter, String nonStriker, String bowler,
                   int totalRuns, int totalWickets, int legalBalls, int target,
                   String commentary) {

    public int runsOnBall() { return runs + extraRuns; }
    public boolean legal() { return extra == null; }
}
