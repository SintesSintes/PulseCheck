package com.pulsecheck.dto.response;

import com.pulsecheck.entity.MonitorStatus;

import java.time.Instant;

public record CheckResultResponse(
        String id,
        String monitorId,
        MonitorStatus status,
        Integer httpStatusCode,
        Long latencyMs,
        String errorMessage,
        Instant checkedAt
) {
}
