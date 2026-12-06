package com.pulsecheck.controller;

import com.pulsecheck.dto.response.HealthResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Clock;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private static final String UP_STATUS = "UP";

    private final Clock clock;

    @Value("${spring.application.name:pulsecheck-backend}")
    private String applicationName;

    @GetMapping
    public Mono<ResponseEntity<HealthResponse>> health() {
        HealthResponse response = new HealthResponse(UP_STATUS, applicationName, clock.instant());
        return Mono.just(ResponseEntity.ok(response));
    }
}
