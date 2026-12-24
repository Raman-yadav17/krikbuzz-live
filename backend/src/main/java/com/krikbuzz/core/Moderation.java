package com.krikbuzz.core;

import java.util.Locale;
import java.util.regex.Pattern;

/** First line of defence. It still works when the LLM is down. */
public final class Moderation {
    private static final Pattern ABUSE = Pattern.compile(
            "\\b(f+u+c+k\\w*|sh+i+t+\\w*|bastard\\w*|bitch\\w*|asshole\\w*|idiot\\w*|moron\\w*|stupid|"
            + "chutiya\\w*|madarchod|bhenchod|behenchod|bhosdi\\w*|gandu|harami|kill yourself|kys)\\b");
    public static boolean obviouslyAbusive(String text) {
        return ABUSE.matcher(text.toLowerCase(Locale.ROOT)).find();
    }

    private Moderation() {}
}
