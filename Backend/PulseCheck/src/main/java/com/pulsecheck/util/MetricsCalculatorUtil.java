package com.pulsecheck.util;

import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.MonitorStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

public final class MetricsCalculatorUtil {

    private static final int SCALE_TWO_DECIMALS = 2;

    private MetricsCalculatorUtil() {
    }

    public record MetricsSummary(double uptimePercentage, long averageLatencyMs, int totalChecks) {
    }

    public static MetricsSummary calculate(List<CheckResult> results) {
        if (results == null || results.isEmpty()) {
            return new MetricsSummary(0.0, 0L, 0);
        }

        int totalChecks = results.size();
        long upCount = results.stream()
                .filter(result -> result.getStatus() == MonitorStatus.UP)
                .count();

        double rawUptime = (upCount * 100.0) / totalChecks;
        double uptimePercentage = BigDecimal.valueOf(rawUptime)
                .setScale(SCALE_TWO_DECIMALS, RoundingMode.HALF_UP)
                .doubleValue();

        long averageLatencyMs = calculateAverageLatency(results);
        return new MetricsSummary(uptimePercentage, averageLatencyMs, totalChecks);
    }

    private static long calculateAverageLatency(List<CheckResult> results) {
        long latencySum = 0L;
        int latencyCount = 0;

        for (CheckResult result : results) {
            if (Objects.nonNull(result.getLatencyMs())) {
                latencySum += result.getLatencyMs();
                latencyCount++;
            }
        }

        if (latencyCount == 0) {
            return 0L;
        }
        return Math.round((double) latencySum / latencyCount);
    }
}
