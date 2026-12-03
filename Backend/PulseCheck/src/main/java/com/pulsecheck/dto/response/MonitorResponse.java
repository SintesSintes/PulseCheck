package com.pulsecheck.dto.response;

import com.pulsecheck.entity.MonitorStatus;

import java.time.Instant;

public record MonitorResponse(
        String id,
        String name,
        String url,
        Integer intervalSeconds,
        Integer timeoutMs,
        Integer expectedStatusCode,
        boolean active,
        MonitorStatus lastStatus,
        Long lastLatencyMs,
        Instant lastCheckedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
