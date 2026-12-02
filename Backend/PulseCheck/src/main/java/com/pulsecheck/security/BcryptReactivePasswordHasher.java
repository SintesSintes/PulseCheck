package com.pulsecheck.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * BCrypt implementation of {@link ReactivePasswordHasher} isolated on {@code boundedElastic}
 * so CPU-intensive hashing never blocks Netty event-loop threads.
 */
@Component
public class BcryptReactivePasswordHasher implements ReactivePasswordHasher {

    private static final int BCRYPT_STRENGTH = 12;

    private final PasswordEncoder delegate = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    @Override
    public Mono<String> hash(String rawPassword) {
        return Mono.fromCallable(() -> delegate.encode(rawPassword))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Boolean> matches(String rawPassword, String encodedPassword) {
        return Mono.fromCallable(() -> delegate.matches(rawPassword, encodedPassword))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
