package com.pulsecheck.service;

import com.pulsecheck.dto.response.StreamTicketResponse;
import com.pulsecheck.security.AuthenticatedUser;
import reactor.core.publisher.Mono;

public interface SseTicketService {

    Mono<StreamTicketResponse> issueTicket(AuthenticatedUser user);
}
