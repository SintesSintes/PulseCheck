package com.pulsecheck.util;

/**
 * Generates cryptographically strong random opaque tokens.
 */
public interface TokenGenerator {

    String generateUrlSafeToken();
}
