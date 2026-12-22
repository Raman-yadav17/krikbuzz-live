package com.krikbuzz.core;

import java.util.List;
import java.util.Random;

/**
 * The state of the match. apply() is the only way it changes, so replaying the
 * stored balls after a restart gives exactly the same state as before.
 */
public class MatchState {
    public static final int OVERS = 20;

    private Ball last;
    private String striker;
    private String nonStriker;
    private int nextBatter;

    public Ball last() { return last; }

    private static boolean inningsOver(Ball b) {
        return b.totalWickets() >= 10 || b.legalBalls() >= OVERS * 6
                || (b.target() > 0 && b.totalRuns() >= b.target());
    }

    private boolean startsNewInnings() { return last == null || inningsOver(last); }

    public void apply(Ball b) {
        if (last == null || last.game() != b.game() || last.innings() != b.innings()) nextBatter = 2;
        striker = b.batter();
        nonStriker = b.nonStriker();
        List<String> squad = Teams.batters(b.innings());
        // A wide or no ball carries one penalty run; only runs that were actually run change ends.
        int ran = b.runs() + Math.max(0, b.extraRuns() - 1);
        if (b.wicket()) {
            striker = nextBatter < squad.size() ? squad.get(nextBatter) : null;
            nextBatter++;
        } else if (ran % 2 == 1) {
            swapEnds();
        }
        if (b.legal() && b.legalBalls() % 6 == 0) swapEnds();
        last = b;
    }

    private void swapEnds() {
        String t = striker;
        striker = nonStriker;
        nonStriker = t;
    }

    /** Creates the next random ball. It does not change the state; call apply() after saving it. */
    public Ball next(Random random) {
        int game = 1, innings = 1, runsSoFar = 0, wickets = 0, legal = 0, target = 0;
        long seq = last == null ? 1 : last.seq() + 1;
        String bat, other;
        if (startsNewInnings()) {
            if (last != null && last.innings() == 1) {
                game = last.game();
                innings = 2;
                target = last.totalRuns() + 1;
            } else if (last != null) {
                game = last.game() + 1;
            }
            bat = Teams.batters(innings).get(0);
            other = Teams.batters(innings).get(1);
        } else {
            game = last.game();
            innings = last.innings();
            runsSoFar = last.totalRuns();
            wickets = last.totalWickets();
            legal = last.legalBalls();
            target = last.target();
            bat = striker;
            other = nonStriker;
        }

        int over = legal / 6 + 1;
        int roll = random.nextInt(100);
        int runs = 0, extraRuns = 0;
        String extra = null;
        boolean wicket = false;
        if (roll < 34) runs = 0;
        else if (roll < 64) runs = 1;
        else if (roll < 74) runs = 2;
        else if (roll < 75) runs = 3;
        else if (roll < 86) runs = 4;
        else if (roll < 91) runs = 6;
        else if (roll < 95) wicket = true;
        else if (roll < 98) { extra = "wide"; extraRuns = 1; }
        else { extra = "noball"; extraRuns = 1; }

        int legalAfter = legal + (extra == null ? 1 : 0);
        int ballNo = extra == null ? (legalAfter - 1) % 6 + 1 : legal % 6 + 1;
        return new Ball(seq, game, innings, over, ballNo, runs, extra, extraRuns, wicket,
                bat, other, Teams.bowler(innings, over),
                runsSoFar + runs + extraRuns, wickets + (wicket ? 1 : 0), legalAfter, target, null);
    }

    /** The over fans may predict now: the first over that has not started yet. */
    public OverId upcoming() {
        if (last == null) return new OverId(1, 1, 1);
        if (!inningsOver(last) && last.over() < OVERS) return new OverId(last.game(), last.innings(), last.over() + 1);
        return last.innings() == 1 ? new OverId(last.game(), 2, 1) : new OverId(last.game() + 1, 1, 1);
    }

    /** True if this ball finished its over (six legal balls, or the innings ended). */
    public static boolean endsOver(Ball b) {
        return (b.legal() && b.legalBalls() % 6 == 0) || inningsOver(b);
    }

    public static boolean endsInnings(Ball b) { return inningsOver(b); }
}
