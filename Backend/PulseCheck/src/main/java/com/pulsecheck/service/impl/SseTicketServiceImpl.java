package com.pulsecheck.service.impl;

import com.pulsecheck.config.SseProperties;
import com.pulsecheck.dto.response.StreamTicketResponse;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.security.store.SseTicketStore;
import com.pulsecheck.service.SseTicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class SseTicketServiceImpl implements SseTicketService {

    private final SseTicketStore sseTicketStore;
    private final SseProperties sseProperties;

    @Override
    public Mono<StreamTicketResponse> issueTicket(AuthenticatedUser user) {
        return sseTicketStore.createTicket(user)
                .map(rawTicket -> new StreamTicketResponse(rawTicket, sseProperties.ticketExpirationSeconds()));
    }
}
