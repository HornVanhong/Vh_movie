package com.moviewebsite.api.common.util;

import java.util.Locale;

/** Builds literal, case-insensitive {@code %…%} LIKE patterns using {@code \} as the escape character. */
public final class LikePatterns {

    private LikePatterns() {}

    /** Escapes {@code \}, {@code %} and {@code _} so user text is matched literally (SPEC-006 §2.10). */
    public static String containsIgnoreCase(String text) {
        String escaped = text.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
