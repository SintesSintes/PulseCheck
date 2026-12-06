package com.pulsecheck.security;

import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.security.store.SseTicketStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SseTicketReactiveAuthenticationManagerTest {

    @Mock
    private SseTicketStore sseTicketStore;

    private SseTicketReactiveAuthenticationManager authenticationManager;

    @BeforeEach
    void setUp() {
        authenticationManager = new SseTicketReactiveAuthenticationManager(sseTicketStore);
    }

    @Test
    void shouldAuthenticateValidSseTicket() {
        AuthenticatedUser principal = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));
        when(sseTicketStore.consumeTicket("valid-ticket")).thenReturn(Mono.just(principal));

        Authentication token = UsernamePasswordAuthenticationToken.unauthenticated("valid-ticket", "valid-ticket");

        StepVerifier.create(authenticationManager.authenticate(token))
                .assertNext(auth -> {
                    assertThat(auth.isAuthenticated()).isTrue();
                    assertThat(auth.getPrincipal()).isEqualTo(principal);
                    assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
                })
                .verifyComplete();
    }

    @Test
    void shouldRejectInvalidOrConsumedSseTicket() {
        when(sseTicketStore.consumeTicket("reused-ticket"))
                .thenReturn(Mono.error(new InvalidTokenException("Expirado")));

        Authentication token = UsernamePasswordAuthenticationToken.unauthenticated("reused-ticket", "reused-ticket");

        StepVerifier.create(authenticationManager.authenticate(token))
                .expectError(BadCredentialsException.class)
                .verify();
    }
}
