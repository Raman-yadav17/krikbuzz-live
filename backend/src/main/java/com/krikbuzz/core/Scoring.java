package com.krikbuzz.core;

import java.util.List;
import java.util.Locale;

public final class Scoring {
    public static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");

    public static String bucketOf(int runs) {
        return runs <= 5 ? "0-5" : runs <= 10 ? "6-10" : "11+";
    }

    /** 10 for the right bucket, 3 for the neighbouring one, otherwise 0. */
    public static int points(String predicted, int overRuns) {
        int distance = Math.abs(BUCKETS.indexOf(predicted) - BUCKETS.indexOf(bucketOf(overRuns)));
        return distance == 0 ? 10 : distance == 1 ? 3 : 0;
    }

    /** "3.4" means three overs and four legal balls. */
    public static String overs(int legalBalls) { return legalBalls / 6 + "." + legalBalls % 6; }

    public static String runRate(int runs, int legalBalls) {
        double rate = legalBalls == 0 ? 0 : runs * 6.0 / legalBalls;
        return String.format(Locale.ROOT, "%.2f", rate);
    }

    private Scoring() {}
}
