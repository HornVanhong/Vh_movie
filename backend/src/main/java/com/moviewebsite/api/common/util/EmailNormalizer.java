package com.moviewebsite.api.common.util;

import java.util.Locale;

/** Single email normalization rule shared by registration, login and admin bootstrap (FR-004, FR-017). */
public final class EmailNormalizer {

    private EmailNormalizer() {}

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
