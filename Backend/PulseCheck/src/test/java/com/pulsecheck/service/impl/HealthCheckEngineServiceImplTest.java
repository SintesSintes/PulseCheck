package com.pulsecheck.service.impl;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.MonitorRepository;
import com.pulsecheck.service.HealthCheckClient;
import com.pulsecheck.service.cache.MonitorCacheStore;
import com.pulsecheck.service.engine.HealthCheckOutcome;
import com.pulsecheck.service.event.CheckResultEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthCheckEngineServiceImplTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T03:00:00Z");

    @Mock
    private MonitorRepository monitorRepository;

    @Mock
    private CheckResultRepository checkResultRepository;

    @Mock
    private HealthCheckClient healthCheckClient;

    @Mock
    private CheckResultEventPublisher eventPublisher;

    @Mock
    private MonitorCacheStore monitorCacheStore;

    private HealthCheckEngineServiceImpl engineService;

    @BeforeEach
    void setUp() {
        lenient().when(monitorCacheStore.evictOnCheckRecorded(any())).thenReturn(Mono.empty());
        EngineProperties engineProperties = new EngineProperties(true, true, 5000L, 10, 5000L);
        engineService = new HealthCheckEngineServiceImpl(
                monitorRepository,
                checkResultRepository,
                healthCheckClient,
                eventPublisher,
                monitorCacheStore,
                engineProperties,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldCheckOnlyDueMonitorsPersistResultUpdateSnapshotEvictCacheAndPublishEvent() {
        Monitor dueNeverChecked = Monitor.builder()
                .id("m-due-null")
                .url("https://a.com")
                .intervalSeconds(30)
                .lastCheckedAt(null)
                .active(true)
                .build();

        Monitor dueElapsed = Monitor.builder()
                .id("m-due-elapsed")
                .url("https://b.com")
                .intervalSeconds(30)
                .lastCheckedAt(FIXED_NOW.minusSeconds(30))
                .active(true)
                .build();

        Monitor notDueYet = Monitor.builder()
                .id("m-not-due")
                .url("https://c.com")
                .intervalSeconds(30)
                .lastCheckedAt(FIXED_NOW.minusSeconds(10))
                .active(true)
                .build();

        when(monitorRepository.findByActiveTrue()).thenReturn(Flux.just(dueNeverChecked, dueElapsed, notDueYet));
        when(healthCheckClient.executeCheck(dueNeverChecked))
                .thenReturn(Mono.just(HealthCheckOutcome.up(200, 42L, FIXED_NOW)));
        when(healthCheckClient.executeCheck(dueElapsed))
                .thenReturn(Mono.just(HealthCheckOutcome.timeout(5000L, "Tiempo de espera agotado", FIXED_NOW)));

        when(checkResultRepository.save(any(CheckResult.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(monitorRepository.updateLastCheckSnapshot(any(), any(), any(), any()))
                .thenReturn(Mono.just(dueNeverChecked));

        StepVerifier.create(engineService.executeTick())
                .expectNextCount(2)
                .verifyComplete();

        verify(healthCheckClient, never()).executeCheck(notDueYet);
        verify(monitorRepository).updateLastCheckSnapshot("m-due-null", MonitorStatus.UP, 42L, FIXED_NOW);
        verify(monitorRepository).updateLastCheckSnapshot("m-due-elapsed", MonitorStatus.TIMEOUT, 5000L, FIXED_NOW);
        verify(monitorCacheStore).evictOnCheckRecorded("m-due-null");
        verify(monitorCacheStore).evictOnCheckRecorded("m-due-elapsed");
        verify(monitorCacheStore, never()).evictOnCheckRecorded("m-not-due");
    }

    @Test
    void shouldIsolateFailureOfOneMonitorWithoutCancellingRemainingChecks() {
        Monitor failingMonitor = Monitor.builder().id("m-fail").url("https://fail.com").intervalSeconds(10).active(true).build();
        Monitor healthyMonitor = Monitor.builder().id("m-ok").url("https://ok.com").intervalSeconds(10).active(true).build();

        when(monitorRepository.findByActiveTrue()).thenReturn(Flux.just(failingMonitor, healthyMonitor));
        when(healthCheckClient.executeCheck(failingMonitor))
                .thenReturn(Mono.error(new IllegalStateException("Fallo inesperado")));
        when(healthCheckClient.executeCheck(healthyMonitor))
                .thenReturn(Mono.just(HealthCheckOutcome.up(200, 25L, FIXED_NOW)));

        when(checkResultRepository.save(any(CheckResult.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(monitorRepository.updateLastCheckSnapshot("m-ok", MonitorStatus.UP, 25L, FIXED_NOW))
                .thenReturn(Mono.just(healthyMonitor));

        StepVerifier.create(engineService.executeTick())
                .assertNext(result -> {
                    assertThat(result.getMonitorId()).isEqualTo("m-ok");
                    assertThat(result.getStatus()).isEqualTo(MonitorStatus.UP);
                })
                .verifyComplete();
    }

    @Test
    void shouldSkipMonitorIfAlreadyInFlightAndAllowAgainAfterCompletion() {
        Monitor slowMonitor = Monitor.builder().id("m-slow").url("https://slow.com").intervalSeconds(10).active(true).build();
        Sinks.One<HealthCheckOutcome> pendingOutcome = Sinks.one();

        when(monitorRepository.findByActiveTrue()).thenReturn(Flux.just(slowMonitor));
        when(healthCheckClient.executeCheck(slowMonitor))
                .thenReturn(pendingOutcome.asMono())
                .thenReturn(Mono.just(HealthCheckOutcome.up(200, 15L, FIXED_NOW)));
        when(checkResultRepository.save(any(CheckResult.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(monitorRepository.updateLastCheckSnapshot("m-slow", MonitorStatus.UP, 15L, FIXED_NOW))
                .thenReturn(Mono.just(slowMonitor));

        StepVerifier.create(
                        Flux.merge(
                                engineService.executeTick(),
                                Flux.defer(() -> {
                                    StepVerifier.create(engineService.executeTick()).verifyComplete();
                                    pendingOutcome.tryEmitValue(HealthCheckOutcome.up(200, 15L, FIXED_NOW));
                                    return Flux.empty();
                                })
                        )
                )
                .expectNextCount(1)
                .verifyComplete();

        StepVerifier.create(engineService.executeTick())
                .expectNextCount(1)
                .verifyComplete();
    }
}
