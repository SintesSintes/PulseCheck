package com.pulsecheck.repository;

import com.pulsecheck.entity.Monitor;
import reactor.core.publisher.Mono;

import java.time.Instant;

public interface MonitorCustomRepository {

    Mono<Monitor> updateMonitorFields(
            String id,
            String name,
            String normalizedUrl,
            Integer intervalSeconds,
            Integer timeoutMs,
            Integer expectedStatusCode,
            Instant updatedAt
    );

    Mono<Monitor> toggleActive(String id, Instant updatedAt);
}
