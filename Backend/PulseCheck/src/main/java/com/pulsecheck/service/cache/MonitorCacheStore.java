package com.pulsecheck.service.cache;

import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.dto.response.MonitorResponse;
import reactor.core.publisher.Mono;

import java.util.List;

public interface MonitorCacheStore {

    Mono<List<MonitorResponse>> getAllMonitors();

    Mono<Void> putAllMonitors(List<MonitorResponse> monitors);

    Mono<MonitorResponse> getMonitorById(String monitorId);

    Mono<Void> putMonitor(MonitorResponse monitor);

    Mono<HistorySummaryResponse> getHistory(String monitorId, int limit);

    Mono<Void> putHistory(String monitorId, int limit, HistorySummaryResponse history);

    Mono<Void> evictOnMonitorMutation(MonitorResponse updatedMonitor);

    Mono<Void> evictOnMonitorDeleted(String monitorId);

    Mono<Void> evictOnCheckRecorded(String monitorId);
}
