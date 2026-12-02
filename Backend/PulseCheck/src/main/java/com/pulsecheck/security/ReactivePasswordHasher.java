package com.pulsecheck.security;

import reactor.core.publisher.Mono;

/**
 * Non-blocking password hashing and verification port.
 */
public interface ReactivePasswordHasher {

    Mono<String> hash(String rawPassword);

    Mono<Boolean> matches(String rawPassword, String encodedPassword);
}
