package com.krikbuzz.core;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** Sliding window: at most max actions per windowMillis for each key. */
public class RateLimiter {
    private final int max;
    private final long windowMillis;
    private final Map<Long, ArrayDeque<Long>> hits = new HashMap<>();

    public RateLimiter(int max, long windowMillis) {
        this.max = max;
        this.windowMillis = windowMillis;
    }

    public synchronized boolean allow(long key, long now) {
        ArrayDeque<Long> times = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() >= windowMillis) times.pollFirst();
        if (times.size() >= max) return false;
        times.addLast(now);
        return true;
    }
}
