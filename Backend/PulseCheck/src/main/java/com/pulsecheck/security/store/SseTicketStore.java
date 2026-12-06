package com.pulsecheck.security.store;

import com.pulsecheck.security.AuthenticatedUser;
import reactor.core.publisher.Mono;

public interface SseTicketStore {

    Mono<String> createTicket(AuthenticatedUser user);

    Mono<AuthenticatedUser> consumeTicket(String rawTicket);
}
