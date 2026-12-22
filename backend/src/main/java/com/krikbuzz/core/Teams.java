package com.krikbuzz.core;

import java.util.List;

/** Fictional teams for the demo match. Innings 1: team A bats. Innings 2: team B bats. */
public final class Teams {
    public static final String A = "Mumbai Mavericks";
    public static final String B = "Chennai Chargers";

    private static final List<String> SQUAD_A = List.of("A. Sharma", "R. Iyer", "K. Menon", "S. Patil",
            "V. Rao", "D. Kulkarni", "M. Shaikh", "P. Nair", "J. Bose", "T. Gill", "H. Dsouza");
    private static final List<String> SQUAD_B = List.of("N. Reddy", "G. Krishnan", "B. Verma", "L. Thomas",
            "C. Pillai", "F. Khan", "E. Das", "O. Singh", "U. Joshi", "Y. Kapoor", "Z. Mirza");

    public static String batting(int innings) { return innings == 1 ? A : B; }
    public static List<String> batters(int innings) { return innings == 1 ? SQUAD_A : SQUAD_B; }

    /** The last five players of the fielding side share the bowling, one over each in turn. */
    public static String bowler(int innings, int over) {
        List<String> fielding = innings == 1 ? SQUAD_B : SQUAD_A;
        return fielding.get(6 + (over - 1) % 5);
    }

    private Teams() {}
}
