package com.pulsecheck.security;

import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.store.TokenBlacklistStore;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Validates JWT signatures/expiration and checks Redis blacklist revocation reactively.
 */
@Component
@RequiredArgsConstructor
public class JwtReactiveAuthenticationManager implements ReactiveAuthenticationManager {

    private final TokenProvider tokenProvider;
    private final TokenBlacklistStore tokenBlacklistStore;

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        Object credentials = authentication.getCredentials();
        if (!(credentials instanceof String rawToken) || rawToken.isBlank()) {
            return Mono.error(new BadCredentialsException("Falta el token de autenticación"));
        }

        return Mono.fromCallable(() -> tokenProvider.parseAndValidate(rawToken))
                .onErrorMap(InvalidTokenException.class, ex -> new BadCredentialsException(ex.getMessage(), ex))
                .flatMap(claims -> tokenBlacklistStore.isBlacklisted(claims.jti())
                        .flatMap(blacklisted -> {
                            if (Boolean.TRUE.equals(blacklisted)) {
                                return Mono.error(new BadCredentialsException("El access token fue revocado"));
                            }
                            AuthenticatedUser principal = new AuthenticatedUser(
                                    claims.userId(),
                                    claims.email(),
                                    claims.roles()
                            );
                            List<SimpleGrantedAuthority> authorities = claims.roles().stream()
                                    .map(role -> new SimpleGrantedAuthority(role.name()))
                                    .toList();
                            return Mono.just(UsernamePasswordAuthenticationToken.authenticated(
                                    principal,
                                    rawToken,
                                    authorities
                            ));
                        }));
    }
}
