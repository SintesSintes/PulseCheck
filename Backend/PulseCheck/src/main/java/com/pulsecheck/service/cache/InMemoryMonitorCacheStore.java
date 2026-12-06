package com.pulsecheck.service.cache;

import com.pulsecheck.config.CacheProperties;
import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.dto.response.MonitorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "none", matchIfMissing = true)
@RequiredArgsConstructor
public class InMemoryMonitorCacheStore implements MonitorCacheStore {

    private final CacheProperties cacheProperties;
    private final Clock clock;

    private final AtomicReference<CacheEntry<List<MonitorResponse>>> allMonitorsCache = new AtomicReference<>();
    private final ConcurrentHashMap<String, CacheEntry<MonitorResponse>> monitorByIdCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ConcurrentHashMap<Integer, CacheEntry<HistorySummaryResponse>>> historyByMonitorCache =
            new ConcurrentHashMap<>();

    @Override
    public Mono<List<MonitorResponse>> getAllMonitors() {
        if (!cacheProperties.enabled()) {
            return Mono.empty();
        }
        return Mono.fromSupplier(() -> {
            CacheEntry<List<MonitorResponse>> entry = allMonitorsCache.get();
            if (entry == null) {
                return null;
            }
            if (!entry.expiresAt().isAfter(clock.instant())) {
                allMonitorsCache.compareAndSet(entry, null);
                return null;
            }
            return entry.value();
        });
    }

    @Override
    public Mono<Void> putAllMonitors(List<MonitorResponse> monitors) {
        if (!cacheProperties.enabled() || monitors == null) {
            return Mono.empty();
        }
        return Mono.fromRunnable(() -> {
            Instant expiresAt = clock.instant().plusSeconds(cacheProperties.monitorsTtlSeconds());
            allMonitorsCache.set(new CacheEntry<>(List.copyOf(monitors), expiresAt));
        });
    }

    @Override
    public Mono<MonitorResponse> getMonitorById(String monitorId) {
        if (!cacheProperties.enabled() || monitorId == null) {
            return Mono.empty();
        }
        return Mono.fromSupplier(() -> {
            CacheEntry<MonitorResponse> entry = monitorByIdCache.get(monitorId);
            if (entry == null) {
                return null;
            }
            if (!entry.expiresAt().isAfter(clock.instant())) {
                monitorByIdCache.remove(monitorId, entry);
                return null;
            }
            return entry.value();
        });
    }

    @Override
    public Mono<Void> putMonitor(MonitorResponse monitor) {
        if (!cacheProperties.enabled() || monitor == null || monitor.id() == null) {
            return Mono.empty();
        }
        return Mono.fromRunnable(() -> writeMonitorEntry(monitor));
    }

    @Override
    public Mono<HistorySummaryResponse> getHistory(String monitorId, int limit) {
        if (!cacheProperties.enabled() || monitorId == null) {
            return Mono.empty();
        }
        return Mono.fromSupplier(() -> {
            ConcurrentHashMap<Integer, CacheEntry<HistorySummaryResponse>> perLimit = historyByMonitorCache.get(monitorId);
            if (perLimit == null) {
                return null;
            }
            CacheEntry<HistorySummaryResponse> entry = perLimit.get(limit);
            if (entry == null) {
                return null;
            }
            if (!entry.expiresAt().isAfter(clock.instant())) {
                perLimit.remove(limit, entry);
                return null;
            }
            return entry.value();
        });
    }

    @Override
    public Mono<Void> putHistory(String monitorId, int limit, HistorySummaryResponse history) {
        if (!cacheProperties.enabled() || monitorId == null || history == null) {
            return Mono.empty();
        }
        return Mono.fromRunnable(() -> {
            Instant expiresAt = clock.instant().plusSeconds(cacheProperties.historyTtlSeconds());
            historyByMonitorCache
                    .computeIfAbsent(monitorId, ignored -> new ConcurrentHashMap<>())
                    .put(limit, new CacheEntry<>(history, expiresAt));
        });
    }

    @Override
    public Mono<Void> evictOnMonitorMutation(MonitorResponse updatedMonitor) {
        return Mono.fromRunnable(() -> {
            allMonitorsCache.set(null);
            if (cacheProperties.enabled() && updatedMonitor != null && updatedMonitor.id() != null) {
                writeMonitorEntry(updatedMonitor);
            } else if (updatedMonitor != null && updatedMonitor.id() != null) {
                monitorByIdCache.remove(updatedMonitor.id());
            }
        });
    }

    @Override
    public Mono<Void> evictOnMonitorDeleted(String monitorId) {
        return Mono.fromRunnable(() -> evictMonitorAndHistory(monitorId));
    }

    @Override
    public Mono<Void> evictOnCheckRecorded(String monitorId) {
        return Mono.fromRunnable(() -> evictMonitorAndHistory(monitorId));
    }

    private void writeMonitorEntry(MonitorResponse monitor) {
        Instant expiresAt = clock.instant().plusSeconds(cacheProperties.monitorsTtlSeconds());
        monitorByIdCache.put(monitor.id(), new CacheEntry<>(monitor, expiresAt));
    }

    private void evictMonitorAndHistory(String monitorId) {
        allMonitorsCache.set(null);
        if (monitorId != null) {
            monitorByIdCache.remove(monitorId);
            historyByMonitorCache.remove(monitorId);
        }
    }

    private record CacheEntry<T>(T value, Instant expiresAt) {
    }
}
