package com.krikbuzz.core;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/**
 * "Ask the match". Every number is computed here from stored balls. The LLM is
 * only allowed to pick an Intent, never to write the answer, so it cannot invent stats.
 */
public final class Answers {

    public enum Intent { SCORE, TOP_SCORER, TOP_WICKET_TAKER, RUN_RATE, TARGET, BATTING_NOW,
        BOWLING_NOW, FOURS, SIXES, EXTRAS, LAST_OVER, PLAYER, UNKNOWN }

    public static final String REFUSAL = "I can't answer that from this match's data. Try asking about the score, "
            + "top scorer, wickets, run rate, target, fours, sixes, extras or a player.";

    /** Things the ball data cannot answer: the future, other matches, facts we do not store. */
    private static final Pattern OUT_OF_SCOPE = Pattern.compile(
            "\\b(will|predict\\w*|chance|odds|yesterday|tomorrow|previous match|last match|ipl|world cup|career|"
            + "history|ever|weather|toss|venue|stadium|umpire|captain|economy|average|partnership)\\b"
            + "|\\b(19|20)\\d\\d\\b|\\bover \\d+|\\d+(st|nd|rd|th) over|powerplay");

    public static boolean outOfScope(String question) {
        return OUT_OF_SCOPE.matcher(question.toLowerCase(Locale.ROOT)).find();
    }

    /** Keyword matching. Works with no LLM at all. */
    public static Intent classify(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        if (outOfScope(q)) return Intent.UNKNOWN;
        if (findPlayer(q) != null) return Intent.PLAYER;
        if (has(q, "top scorer|highest scorer|most runs|best batter|best batsman")) return Intent.TOP_SCORER;
        if (has(q, "most wickets|top wicket|best bowler")) return Intent.TOP_WICKET_TAKER;
        if (has(q, "target|need|required|chase|chasing")) return Intent.TARGET;
        if (has(q, "run rate|runrate")) return Intent.RUN_RATE;
        if (has(q, "last over|previous over|this over")) return Intent.LAST_OVER;
        if (has(q, "sixes|six\\b")) return Intent.SIXES;
        if (has(q, "fours|boundar|four\\b")) return Intent.FOURS;
        if (has(q, "extras|wides|no ?balls")) return Intent.EXTRAS;
        if (has(q, "bowling|bowler")) return Intent.BOWLING_NOW;
        if (has(q, "batting|batter|batsman|on strike")) return Intent.BATTING_NOW;
        if (has(q, "score|how many runs|wickets|how many overs")) return Intent.SCORE;
        return Intent.UNKNOWN;
    }

    private static boolean has(String q, String regex) { return Pattern.compile(regex).matcher(q).find(); }

    private static String findPlayer(String q) {
        for (int innings = 1; innings <= 2; innings++) {
            for (String name : Teams.batters(innings)) {
                String surname = name.substring(name.indexOf(' ') + 1).toLowerCase(Locale.ROOT);
                if (has(q, "\\b" + surname + "\\b")) return name;
            }
        }
        return null;
    }

    /** balls must be every ball of the current game, in seq order. */
    public static String answer(Intent intent, String question, List<Ball> balls) {
        if (intent == Intent.UNKNOWN) return REFUSAL;
        if (balls.isEmpty()) return "The match has not started yet.";
        Ball now = balls.get(balls.size() - 1);
        String q = question.toLowerCase(Locale.ROOT);
        return switch (intent) {
            case SCORE -> scores(balls);
            case RUN_RATE -> "Current run rate of " + Teams.batting(now.innings()) + " is "
                    + Scoring.runRate(now.totalRuns(), now.legalBalls()) + ".";
            case TARGET -> target(now);
            case TOP_SCORER -> leader(balls, Ball::batter, Ball::runs, "Top scorer", "runs", "No runs off the bat yet.");
            case TOP_WICKET_TAKER -> leader(balls, Ball::bowler, b -> b.wicket() ? 1 : 0,
                    "Most wickets", "wickets", "No wickets yet.");
            case FOURS -> boundaries(balls, 4, "fours");
            case SIXES -> boundaries(balls, 6, "sixes");
            case EXTRAS -> "Extras in this match so far: " + balls.stream().mapToInt(Ball::extraRuns).sum() + ".";
            case BATTING_NOW -> "At the last ball, " + now.batter() + " was on strike with " + now.nonStriker()
                    + " at the other end.";
            case BOWLING_NOW -> now.bowler() + " bowled the latest ball.";
            case LAST_OVER -> "Over " + now.over() + " (innings " + now.innings() + ") has produced "
                    + balls.stream().filter(b -> b.innings() == now.innings() && b.over() == now.over())
                    .mapToInt(Ball::runsOnBall).sum() + " runs"
                    + (MatchState.endsOver(now) ? "." : " so far.");
            case PLAYER -> {
                String name = findPlayer(q);
                yield name == null ? REFUSAL : player(balls, name, q.contains("wicket"));
            }
            case UNKNOWN -> REFUSAL;
        };
    }

    private static String scores(List<Ball> balls) {
        Map<Integer, Ball> latest = new TreeMap<>();
        balls.forEach(b -> latest.put(b.innings(), b));
        List<String> parts = new ArrayList<>();
        latest.forEach((innings, b) -> parts.add(Teams.batting(innings) + " " + b.totalRuns() + "/"
                + b.totalWickets() + " in " + Scoring.overs(b.legalBalls()) + " overs"));
        return String.join("; ", parts) + ".";
    }

    private static String target(Ball now) {
        if (now.innings() == 1) return "No target yet: " + Teams.A + " are still batting first.";
        int need = now.target() - now.totalRuns();
        if (need <= 0) return Teams.B + " have reached the target of " + now.target() + ".";
        int left = MatchState.OVERS * 6 - now.legalBalls();
        if (now.totalWickets() >= 10 || left == 0) return Teams.B + " finished " + need + " short of " + now.target() + ".";
        return Teams.B + " need " + need + " from " + left + " balls (target " + now.target()
                + ", required rate " + Scoring.runRate(need, left) + ").";
    }

    private static Map<String, Integer> tally(List<Ball> balls, java.util.function.Function<Ball, String> who,
                                              ToIntFunction<Ball> value) {
        Map<String, Integer> totals = new LinkedHashMap<>();
        balls.forEach(b -> totals.merge(who.apply(b), value.applyAsInt(b), Integer::sum));
        return totals;
    }

    private static String leader(List<Ball> balls, java.util.function.Function<Ball, String> who,
                                 ToIntFunction<Ball> value, String label, String unit, String none) {
        Map<String, Integer> totals = tally(balls, who, value);
        int best = totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (best == 0) return none;
        String names = String.join(" and ", totals.entrySet().stream()
                .filter(e -> e.getValue() == best).map(Map.Entry::getKey).toList());
        return label + " so far: " + names + " with " + best + " " + unit + ".";
    }

    private static String boundaries(List<Ball> balls, int runs, String label) {
        Predicate<Ball> hit = b -> b.runs() == runs;
        long total = balls.stream().filter(hit).count();
        if (total == 0) return "No " + label + " yet.";
        return "Total " + label + ": " + total + ". "
                + leader(balls, Ball::batter, b -> hit.test(b) ? 1 : 0, "Most " + label, label, "");
    }

    private static String player(List<Ball> balls, String name, boolean wickets) {
        if (wickets) {
            long taken = balls.stream().filter(b -> b.wicket() && b.bowler().equals(name)).count();
            return name + " has taken " + taken + " wickets.";
        }
        List<Ball> faced = balls.stream()
                .filter(b -> b.batter().equals(name) && !"wide".equals(b.extra())).toList();
        if (faced.isEmpty()) return name + " has not faced a ball in this match yet.";
        return name + " has " + faced.stream().mapToInt(Ball::runs).sum() + " runs off " + faced.size() + " balls"
                + (faced.stream().anyMatch(Ball::wicket) ? " and is out." : ".");
    }

    private Answers() {}
}
