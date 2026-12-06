package com.pulsecheck.service.impl;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.MonitorRepository;
import com.pulsecheck.service.HealthCheckClient;
import com.pulsecheck.service.HealthCheckEngineService;
import com.pulsecheck.service.cache.MonitorCacheStore;
import com.pulsecheck.service.engine.HealthCheckOutcome;
import com.pulsecheck.service.event.CheckResultEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckEngineServiceImpl implements HealthCheckEngineService {

    private final MonitorRepository monitorRepository;
    private final CheckResultRepository checkResultRepository;
    private final HealthCheckClient healthCheckClient;
    private final CheckResultEventPublisher checkResultEventPublisher;
    private final MonitorCacheStore monitorCacheStore;
    private final EngineProperties engineProperties;
    private final Clock clock;

    private final Set<String> inFlightMonitorIds = ConcurrentHashMap.newKeySet();

    @Override
    public Flux<CheckResult> executeTick() {
        Instant now = clock.instant();

        return monitorRepository.findByActiveTrue()
                .filter(monitor -> isDue(monitor, now))
                .filter(monitor -> monitor.getId() != null && inFlightMonitorIds.add(monitor.getId()))
                .flatMap(this::checkAndPersistSafely, engineProperties.maxConcurrency())
                .onErrorResume(ex -> {
                    log.error("Error en el ciclo de ejecución de health checks: {}", ex.getMessage());
                    return Flux.empty();
                });
    }

    boolean isDue(Monitor monitor, Instant now) {
        if (monitor.getLastCheckedAt() == null) {
            return true;
        }
        int intervalSeconds = monitor.getIntervalSeconds() != null ? monitor.getIntervalSeconds() : 0;
        Instant nextCheckAt = monitor.getLastCheckedAt().plusSeconds(intervalSeconds);
        return !now.isBefore(nextCheckAt);
    }

    private Mono<CheckResult> checkAndPersistSafely(Monitor monitor) {
        return healthCheckClient.executeCheck(monitor)
                .flatMap(outcome -> persistOutcome(monitor, outcome))
                .onErrorResume(ex -> {
                    log.warn("Fallo aislado al verificar el monitor {}: {}", monitor.getId(), ex.getMessage());
                    return Mono.empty();
                })
                .doFinally(signalType -> inFlightMonitorIds.remove(monitor.getId()));
    }

    private Mono<CheckResult> persistOutcome(Monitor monitor, HealthCheckOutcome outcome) {
        CheckResult result = outcome.toEntity(monitor.getId());
        return checkResultRepository.save(result)
                .flatMap(savedResult -> monitorRepository.updateLastCheckSnapshot(
                                monitor.getId(),
                                savedResult.getStatus(),
                                savedResult.getLatencyMs(),
                                savedResult.getCheckedAt()
                        )
                        .flatMap(updatedMonitor -> monitorCacheStore.evictOnCheckRecorded(monitor.getId())
                                .thenReturn(updatedMonitor))
                        .doOnNext(ignored -> checkResultEventPublisher.publish(savedResult))
                        .thenReturn(savedResult));
    }
}
