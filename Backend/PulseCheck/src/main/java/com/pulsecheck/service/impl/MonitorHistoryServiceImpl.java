package com.pulsecheck.service.impl;

import com.pulsecheck.dto.response.CheckResultResponse;
import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.exception.ResourceNotFoundException;
import com.pulsecheck.mapper.CheckResultMapper;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.MonitorRepository;
import com.pulsecheck.service.MonitorHistoryService;
import com.pulsecheck.service.cache.MonitorCacheStore;
import com.pulsecheck.util.MetricsCalculatorUtil;
import com.pulsecheck.util.MetricsCalculatorUtil.MetricsSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MonitorHistoryServiceImpl implements MonitorHistoryService {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 200;

    private final MonitorRepository monitorRepository;
    private final CheckResultRepository checkResultRepository;
    private final CheckResultMapper checkResultMapper;
    private final MonitorCacheStore monitorCacheStore;

    @Override
    public Mono<HistorySummaryResponse> getHistory(String monitorId, Integer requestedLimit) {
        int sanitizedLimit = sanitizeLimit(requestedLimit);

        return monitorCacheStore.getHistory(monitorId, sanitizedLimit)
                .switchIfEmpty(Mono.defer(() -> fetchAndComputeHistory(monitorId, sanitizedLimit)
                        .flatMap(summary -> monitorCacheStore.putHistory(monitorId, sanitizedLimit, summary)
                                .thenReturn(summary))));
    }

    private Mono<HistorySummaryResponse> fetchAndComputeHistory(String monitorId, int sanitizedLimit) {
        return monitorRepository.existsById(monitorId)
                .flatMap(exists -> {
                    if (!Boolean.TRUE.equals(exists)) {
                        return Mono.error(new ResourceNotFoundException("No se encontró el monitor con id: " + monitorId));
                    }
                    return checkResultRepository
                            .findByMonitorIdOrderByCheckedAtDesc(monitorId, PageRequest.of(0, sanitizedLimit))
                            .collectList()
                            .map(results -> {
                                MetricsSummary summary = MetricsCalculatorUtil.calculate(results);
                                List<CheckResultResponse> responses = results.stream()
                                        .map(checkResultMapper::toResponse)
                                        .toList();
                                return new HistorySummaryResponse(
                                        monitorId,
                                        summary.uptimePercentage(),
                                        summary.averageLatencyMs(),
                                        summary.totalChecks(),
                                        responses
                                );
                            });
                });
    }

    int sanitizeLimit(Integer requestedLimit) {
        if (requestedLimit == null || requestedLimit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(requestedLimit, MAX_LIMIT);
    }
}
