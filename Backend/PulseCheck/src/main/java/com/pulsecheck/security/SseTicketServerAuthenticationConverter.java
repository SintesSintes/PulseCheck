package com.pulsecheck.security;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class SseTicketServerAuthenticationConverter implements ServerAuthenticationConverter {

    private static final String TICKET_QUERY_PARAM = "ticket";

    @Override
    public Mono<Authentication> convert(ServerWebExchange exchange) {
        return Mono.justOrEmpty(exchange.getRequest().getQueryParams().getFirst(TICKET_QUERY_PARAM))
                .map(String::trim)
                .filter(ticket -> !ticket.isEmpty())
                .map(ticket -> UsernamePasswordAuthenticationToken.unauthenticated(ticket, ticket));
    }
}
