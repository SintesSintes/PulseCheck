package com.pulsecheck.security;

import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.store.SseTicketStore;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SseTicketReactiveAuthenticationManager implements ReactiveAuthenticationManager {

    private final SseTicketStore sseTicketStore;

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        Object credentials = authentication.getCredentials();
        if (!(credentials instanceof String rawTicket) || rawTicket.isBlank()) {
            return Mono.error(new BadCredentialsException("Falta el ticket de autenticación SSE"));
        }

        return sseTicketStore.consumeTicket(rawTicket)
                .onErrorMap(InvalidTokenException.class, ex -> new BadCredentialsException(ex.getMessage(), ex))
                .map(principal -> {
                    List<SimpleGrantedAuthority> authorities = principal.roles().stream()
                            .map(role -> new SimpleGrantedAuthority(role.name()))
                            .toList();
                    return UsernamePasswordAuthenticationToken.authenticated(principal, rawTicket, authorities);
                });
    }
}
