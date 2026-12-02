package com.pulsecheck.util;

/**
 * Deterministic one-way hashing contract for opaque tokens before storage.
 */
public interface TokenHasher {

    String hash(String rawToken);
}
