package com.krikbuzz.core;

/** game counts how many times the demo match has looped, so predictions never collide. */
public record OverId(int game, int innings, int over) {}
