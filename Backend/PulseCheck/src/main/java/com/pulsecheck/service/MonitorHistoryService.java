package com.pulsecheck.service;

import com.pulsecheck.dto.response.HistorySummaryResponse;
import reactor.core.publisher.Mono;

public interface MonitorHistoryService {

    Mono<HistorySummaryResponse> getHistory(String monitorId, Integer limit);
}
