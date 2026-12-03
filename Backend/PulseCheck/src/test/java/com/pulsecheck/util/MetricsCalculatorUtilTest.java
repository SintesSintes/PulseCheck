package com.pulsecheck.util;

import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.util.MetricsCalculatorUtil.MetricsSummary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MetricsCalculatorUtilTest {

    @Test
    void shouldReturnZeroMetricsForNullOrEmptyList() {
        MetricsSummary nullSummary = MetricsCalculatorUtil.calculate(null);
        MetricsSummary emptySummary = MetricsCalculatorUtil.calculate(List.of());

        assertThat(nullSummary).isEqualTo(new MetricsSummary(0.0, 0L, 0));
        assertThat(emptySummary).isEqualTo(new MetricsSummary(0.0, 0L, 0));
    }

    @Test
    void shouldCalculateFullUptimeAndRoundedAverageLatency() {
        List<CheckResult> results = List.of(
                CheckResult.builder().status(MonitorStatus.UP).latencyMs(10L).build(),
                CheckResult.builder().status(MonitorStatus.UP).latencyMs(21L).build()
        );

        MetricsSummary summary = MetricsCalculatorUtil.calculate(results);

        assertThat(summary.uptimePercentage()).isEqualTo(100.0);
        assertThat(summary.averageLatencyMs()).isEqualTo(16L);
        assertThat(summary.totalChecks()).isEqualTo(2);
    }

    @Test
    void shouldCalculateMixedStatusesWithTwoDecimalPrecision() {
        List<CheckResult> results = List.of(
                CheckResult.builder().status(MonitorStatus.UP).latencyMs(100L).build(),
                CheckResult.builder().status(MonitorStatus.UP).latencyMs(150L).build(),
                CheckResult.builder().status(MonitorStatus.TIMEOUT).latencyMs(5000L).build()
        );

        MetricsSummary summary = MetricsCalculatorUtil.calculate(results);

        assertThat(summary.uptimePercentage()).isEqualTo(66.67);
        assertThat(summary.averageLatencyMs()).isEqualTo(1750L);
        assertThat(summary.totalChecks()).isEqualTo(3);
    }

    @Test
    void shouldCalculateZeroUptimeAndIgnoreNullLatencies() {
        List<CheckResult> results = List.of(
                CheckResult.builder().status(MonitorStatus.DOWN).latencyMs(null).build(),
                CheckResult.builder().status(MonitorStatus.TIMEOUT).latencyMs(null).build()
        );

        MetricsSummary summary = MetricsCalculatorUtil.calculate(results);

        assertThat(summary.uptimePercentage()).isEqualTo(0.0);
        assertThat(summary.averageLatencyMs()).isEqualTo(0L);
        assertThat(summary.totalChecks()).isEqualTo(2);
    }
}
