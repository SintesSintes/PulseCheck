package com.pulsecheck.service.cache;

import com.pulsecheck.config.CacheProperties;
import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.dto.response.MonitorResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "redis")
@RequiredArgsConstructor
public class RedisMonitorCacheStore implements MonitorCacheStore {

    private static final String ALL_MONITORS_KEY = "cache:monitors:all";
    private static final String MONITOR_ID_PREFIX = "cache:monitors:id:";
    private static final String HISTORY_PREFIX = "cache:monitors:history:";
    private static final String HISTORY_INDEX_PREFIX = "cache:monitors:history-keys:";
    private static final TypeReference<List<MonitorResponse>> MONITOR_LIST_TYPE = new TypeReference<>() {
    };

    private final ReactiveStringRedisTemplate redisTemplate;
    private final CacheProperties cacheProperties;
    private final ObjectMapper objectMapper;

    @Override
    public Mono<List<MonitorResponse>> getAllMonitors() {
        if (!cacheProperties.enabled()) {
            return Mono.empty();
        }
        return redisTemplate.opsForValue()
                .get(ALL_MONITORS_KEY)
                .map(payload -> objectMapper.readValue(payload, MONITOR_LIST_TYPE))
                .onErrorResume(ex -> {
                    log.warn("Fallo al leer caché de listado de monitores en Redis: {}", ex.getMessage());
                    return Mono.empty();
                });
    }

    @Override
    public Mono<Void> putAllMonitors(List<MonitorResponse> monitors) {
        if (!cacheProperties.enabled() || monitors == null) {
            return Mono.empty();
        }
        return Mono.defer(() -> {
            String payload = objectMapper.writeValueAsString(monitors);
            Duration ttl = Duration.ofSeconds(cacheProperties.monitorsTtlSeconds());
            return redisTemplate.opsForValue()
                    .set(ALL_MONITORS_KEY, payload, ttl)
                    .then();
        }).onErrorResume(ex -> {
            log.warn("Fallo al guardar caché de listado de monitores en Redis: {}", ex.getMessage());
            return Mono.empty();
        });
    }

    @Override
    public Mono<MonitorResponse> getMonitorById(String monitorId) {
        if (!cacheProperties.enabled() || monitorId == null) {
            return Mono.empty();
        }
        return redisTemplate.opsForValue()
                .get(buildMonitorKey(monitorId))
                .map(payload -> objectMapper.readValue(payload, MonitorResponse.class))
                .onErrorResume(ex -> {
                    log.warn("Fallo al leer caché del monitor {} en Redis: {}", monitorId, ex.getMessage());
                    return Mono.empty();
                });
    }

    @Override
    public Mono<Void> putMonitor(MonitorResponse monitor) {
        if (!cacheProperties.enabled() || monitor == null || monitor.id() == null) {
            return Mono.empty();
        }
        return Mono.defer(() -> {
            String payload = objectMapper.writeValueAsString(monitor);
            Duration ttl = Duration.ofSeconds(cacheProperties.monitorsTtlSeconds());
            return redisTemplate.opsForValue()
                    .set(buildMonitorKey(monitor.id()), payload, ttl)
                    .then();
        }).onErrorResume(ex -> {
            log.warn("Fallo al guardar caché del monitor {} en Redis: {}", monitor.id(), ex.getMessage());
            return Mono.empty();
        });
    }

    @Override
    public Mono<HistorySummaryResponse> getHistory(String monitorId, int limit) {
        if (!cacheProperties.enabled() || monitorId == null) {
            return Mono.empty();
        }
        return redisTemplate.opsForValue()
                .get(buildHistoryKey(monitorId, limit))
                .map(payload -> objectMapper.readValue(payload, HistorySummaryResponse.class))
                .onErrorResume(ex -> {
                    log.warn("Fallo al leer caché de historial del monitor {} en Redis: {}", monitorId, ex.getMessage());
                    return Mono.empty();
                });
    }

    @Override
    public Mono<Void> putHistory(String monitorId, int limit, HistorySummaryResponse history) {
        if (!cacheProperties.enabled() || monitorId == null || history == null) {
            return Mono.empty();
        }
        return Mono.defer(() -> {
            String payload = objectMapper.writeValueAsString(history);
            String historyKey = buildHistoryKey(monitorId, limit);
            String indexKey = buildHistoryIndexKey(monitorId);
            Duration ttl = Duration.ofSeconds(cacheProperties.historyTtlSeconds());
            Duration indexTtl = ttl.plusSeconds(10);

            return redisTemplate.opsForValue()
                    .set(historyKey, payload, ttl)
                    .then(redisTemplate.opsForSet().add(indexKey, historyKey))
                    .then(redisTemplate.expire(indexKey, indexTtl))
                    .then();
        }).onErrorResume(ex -> {
            log.warn("Fallo al guardar caché de historial del monitor {} en Redis: {}", monitorId, ex.getMessage());
            return Mono.empty();
        });
    }

    @Override
    public Mono<Void> evictOnMonitorMutation(MonitorResponse updatedMonitor) {
        Mono<Long> evictAll = redisTemplate.delete(ALL_MONITORS_KEY);
        Mono<Void> updateOrRemoveMonitor = (updatedMonitor != null && updatedMonitor.id() != null)
                ? (cacheProperties.enabled()
                    ? putMonitor(updatedMonitor)
                    : redisTemplate.delete(buildMonitorKey(updatedMonitor.id())).then())
                : Mono.empty();

        return Mono.when(evictAll, updateOrRemoveMonitor)
                .onErrorResume(ex -> {
                    log.warn("Fallo al sincronizar caché en mutación de monitor en Redis: {}", ex.getMessage());
                    return Mono.empty();
                });
    }

    @Override
    public Mono<Void> evictOnMonitorDeleted(String monitorId) {
        return evictMonitorAndHistoryKeys(monitorId);
    }

    @Override
    public Mono<Void> evictOnCheckRecorded(String monitorId) {
        return evictMonitorAndHistoryKeys(monitorId);
    }

    private Mono<Void> evictMonitorAndHistoryKeys(String monitorId) {
        if (monitorId == null) {
            return redisTemplate.delete(ALL_MONITORS_KEY)
                    .then()
                    .onErrorResume(ex -> {
                        log.warn("Fallo al invalidar caché global de monitores en Redis: {}", ex.getMessage());
                        return Mono.empty();
                    });
        }

        String indexKey = buildHistoryIndexKey(monitorId);
        return redisTemplate.opsForSet()
                .members(indexKey)
                .collectList()
                .flatMap(historyKeys -> {
                    List<String> keysToDelete = new ArrayList<>(historyKeys.size() + 3);
                    keysToDelete.add(ALL_MONITORS_KEY);
                    keysToDelete.add(buildMonitorKey(monitorId));
                    keysToDelete.add(indexKey);
                    keysToDelete.addAll(historyKeys);
                    return redisTemplate.delete(Flux.fromIterable(keysToDelete)).then();
                })
                .onErrorResume(ex -> {
                    log.warn("Fallo al invalidar caché del monitor {} en Redis: {}", monitorId, ex.getMessage());
                    return Mono.empty();
                });
    }

    private String buildMonitorKey(String monitorId) {
        return MONITOR_ID_PREFIX + monitorId;
    }

    private String buildHistoryKey(String monitorId, int limit) {
        return HISTORY_PREFIX + monitorId + ":" + limit;
    }

    private String buildHistoryIndexKey(String monitorId) {
        return HISTORY_INDEX_PREFIX + monitorId;
    }
}
