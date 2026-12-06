package com.pulsecheck.controller;

import com.pulsecheck.dto.response.MonitorCheckEvent;
import com.pulsecheck.dto.response.StreamTicketResponse;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.service.MonitorStreamService;
import com.pulsecheck.service.SseTicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/monitors")
@RequiredArgsConstructor
public class MonitorStreamController {

    private static final String ACCEL_BUFFERING_HEADER = "X-Accel-Buffering";

    private final MonitorStreamService monitorStreamService;
    private final SseTicketService sseTicketService;

    @PostMapping("/stream-ticket")
    public Mono<ResponseEntity<StreamTicketResponse>> issueStreamTicket(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return sseTicketService.issueTicket(authenticatedUser)
                .map(ticket -> ResponseEntity.ok()
                        .header(HttpHeaders.CACHE_CONTROL, "no-store")
                        .body(ticket));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<MonitorCheckEvent>> stream(ServerHttpResponse httpResponse) {
        httpResponse.getHeaders().set(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform");
        httpResponse.getHeaders().set(ACCEL_BUFFERING_HEADER, "no");
        return monitorStreamService.subscribe();
    }
}
