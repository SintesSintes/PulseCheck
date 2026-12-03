package com.pulsecheck.service.engine;

import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.MonitorStatus;

import java.time.Instant;

public record HealthCheckOutcome(
        MonitorStatus status,
        Integer httpStatusCode,
        long latencyMs,
        String errorMessage,
        Instant checkedAt
) {

    public static HealthCheckOutcome up(int httpStatusCode, long latencyMs, Instant checkedAt) {
        return new HealthCheckOutcome(MonitorStatus.UP, httpStatusCode, latencyMs, null, checkedAt);
    }

    public static HealthCheckOutcome down(Integer httpStatusCode, long latencyMs, String errorMessage, Instant checkedAt) {
        return new HealthCheckOutcome(MonitorStatus.DOWN, httpStatusCode, latencyMs, errorMessage, checkedAt);
    }

    public static HealthCheckOutcome timeout(long latencyMs, String errorMessage, Instant checkedAt) {
        return new HealthCheckOutcome(MonitorStatus.TIMEOUT, null, latencyMs, errorMessage, checkedAt);
    }

    public CheckResult toEntity(String monitorId) {
        return CheckResult.builder()
                .monitorId(monitorId)
                .status(status)
                .httpStatusCode(httpStatusCode)
                .latencyMs(latencyMs)
                .errorMessage(errorMessage)
                .checkedAt(checkedAt)
                .build();
    }
}
