package com.pulsecheck.service.impl;

import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.exception.ResourceNotFoundException;
import com.pulsecheck.mapper.CheckResultMapper;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.MonitorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonitorHistoryServiceImplTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T03:00:00Z");

    @Mock
    private MonitorRepository monitorRepository;

    @Mock
    private CheckResultRepository checkResultRepository;

    private MonitorHistoryServiceImpl historyService;

    @BeforeEach
    void setUp() {
        historyService = new MonitorHistoryServiceImpl(
                monitorRepository,
                checkResultRepository,
                new CheckResultMapper()
        );
    }

    @Test
    void shouldReturnNotFoundWhenMonitorDoesNotExist() {
        when(monitorRepository.existsById("missing")).thenReturn(Mono.just(false));

        StepVerifier.create(historyService.getHistory("missing", 50))
                .expectError(ResourceNotFoundException.class)
                .verify();

        verifyNoInteractions(checkResultRepository);
    }

    @Test
    void shouldReturnEmptySummaryWhenMonitorHasNoChecksYet() {
        when(monitorRepository.existsById("mon-1")).thenReturn(Mono.just(true));
        when(checkResultRepository.findByMonitorIdOrderByCheckedAtDesc("mon-1", PageRequest.of(0, 50)))
                .thenReturn(Flux.empty());

        StepVerifier.create(historyService.getHistory("mon-1", null))
                .assertNext(summary -> {
                    assertThat(summary.monitorId()).isEqualTo("mon-1");
                    assertThat(summary.uptimePercentage()).isEqualTo(0.0);
                    assertThat(summary.averageLatencyMs()).isEqualTo(0L);
                    assertThat(summary.totalChecks()).isZero();
                    assertThat(summary.checks()).isEmpty();
                })
                .verifyComplete();
    }

    @Test
    void shouldSanitizeOutOfRangeLimitsAndComputeMetrics() {
        CheckResult upCheck = CheckResult.builder()
                .id("c2")
                .monitorId("mon-1")
                .status(MonitorStatus.UP)
                .httpStatusCode(200)
                .latencyMs(80L)
                .checkedAt(FIXED_NOW)
                .build();

        CheckResult downCheck = CheckResult.builder()
                .id("c1")
                .monitorId("mon-1")
                .status(MonitorStatus.DOWN)
                .httpStatusCode(500)
                .latencyMs(120L)
                .errorMessage("Código HTTP inesperado: 500 (esperado 200)")
                .checkedAt(FIXED_NOW.minusSeconds(30))
                .build();

        when(monitorRepository.existsById("mon-1")).thenReturn(Mono.just(true));
        when(checkResultRepository.findByMonitorIdOrderByCheckedAtDesc("mon-1", PageRequest.of(0, 200)))
                .thenReturn(Flux.just(upCheck, downCheck));

        StepVerifier.create(historyService.getHistory("mon-1", 999))
                .assertNext(summary -> {
                    assertThat(summary.uptimePercentage()).isEqualTo(50.0);
                    assertThat(summary.averageLatencyMs()).isEqualTo(100L);
                    assertThat(summary.totalChecks()).isEqualTo(2);
                    assertThat(summary.checks()).hasSize(2);
                    assertThat(summary.checks().get(0).id()).isEqualTo("c2");
                })
                .verifyComplete();

        verify(checkResultRepository).findByMonitorIdOrderByCheckedAtDesc("mon-1", PageRequest.of(0, 200));
    }
}
