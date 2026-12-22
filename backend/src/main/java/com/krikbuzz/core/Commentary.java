package com.krikbuzz.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Commentary {

    /** The only facts the LLM is given. */
    public static String facts(Ball b) {
        String result = b.wicket() ? "WICKET, batter is out"
                : b.extra() != null ? b.extra() + ", " + b.runsOnBall() + " run(s)"
                : b.runs() + " run(s)";
        return "Over " + b.over() + ", ball " + b.ballNo() + ". Bowler " + b.bowler() + ". Batter " + b.batter()
                + ". Result: " + result + ". Score now " + b.totalRuns() + "/" + b.totalWickets() + ".";
    }

    /** Used when there is no LLM key, the call fails, or the LLM's line is rejected. */
    public static String template(Ball b) {
        if (b.wicket()) return "OUT! " + b.bowler() + " gets " + b.batter() + ".";
        if ("wide".equals(b.extra())) return "Wide from " + b.bowler() + ".";
        if ("noball".equals(b.extra())) return "No ball! " + b.bowler() + " oversteps.";
        return switch (b.runs()) {
            case 0 -> "Dot ball. " + b.bowler() + " keeps " + b.batter() + " quiet.";
            case 4 -> "FOUR! " + b.batter() + " finds the boundary.";
            case 6 -> "SIX! " + b.batter() + " sends it over the rope.";
            default -> b.batter() + " takes " + b.runs() + ".";
        };
    }

    private static final Pattern NUMBER = Pattern.compile("\\d+");

    /** Rejects a line that mentions any number that was not in the facts. */
    public static boolean grounded(String line, String facts) {
        if (line == null || line.isBlank() || line.length() > 200) return false;
        var allowed = NUMBER.matcher(facts).results().map(r -> r.group()).toList();
        Matcher m = NUMBER.matcher(line);
        while (m.find()) if (!allowed.contains(m.group())) return false;
        return true;
    }

    private Commentary() {}
}
