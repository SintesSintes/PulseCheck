package com.pulsecheck.dto.response;

import java.util.List;

public record HistorySummaryResponse(
        String monitorId,
        double uptimePercentage,
        long averageLatencyMs,
        int totalChecks,
        List<CheckResultResponse> checks
) {
}
