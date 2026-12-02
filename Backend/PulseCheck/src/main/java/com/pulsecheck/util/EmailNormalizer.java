package com.pulsecheck.util;

import java.util.Locale;
import java.util.Objects;

/**
 * Deterministic email normalization utility preventing case/whitespace duplicates.
 */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalize(String rawEmail) {
        Objects.requireNonNull(rawEmail, "rawEmail must not be null");
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }
}
