package com.pulsecheck.dto.response;

import com.pulsecheck.entity.MonitorStatus;

import java.time.Instant;

public record MonitorCheckEvent(
        String monitorId,
        MonitorStatus status,
        Integer httpStatusCode,
        Long latencyMs,
        Instant checkedAt
) {
}
