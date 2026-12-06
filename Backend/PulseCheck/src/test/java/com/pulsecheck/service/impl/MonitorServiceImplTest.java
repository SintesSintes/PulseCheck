package com.pulsecheck.service.impl;

import com.pulsecheck.config.CacheProperties;
import com.pulsecheck.dto.request.CreateMonitorRequest;
import com.pulsecheck.dto.request.UpdateMonitorRequest;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.exception.DuplicateResourceException;
import com.pulsecheck.exception.InvalidUrlException;
import com.pulsecheck.exception.ResourceNotFoundException;
import com.pulsecheck.mapper.MonitorMapper;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.MonitorRepository;
import com.pulsecheck.service.cache.InMemoryMonitorCacheStore;
import com.pulsecheck.service.cache.MonitorCacheStore;
import com.pulsecheck.service.engine.SsrfProtectionGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonitorServiceImplTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T02:00:00Z");

    @Mock
    private MonitorRepository monitorRepository;

    @Mock
    private CheckResultRepository checkResultRepository;

    @Mock
    private SsrfProtectionGuard ssrfProtectionGuard;

    private MonitorCacheStore monitorCacheStore;
    private MonitorServiceImpl monitorService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        monitorCacheStore = new InMemoryMonitorCacheStore(new CacheProperties(true, 60L, 30L), clock);
        monitorService = new MonitorServiceImpl(
                monitorRepository,
                checkResultRepository,
                new MonitorMapper(),
                ssrfProtectionGuard,
                monitorCacheStore,
                clock
        );
    }

    @Test
    void shouldCreateMonitorWithNormalizedUrlAndPendingStatusInSingleRoundTrip() {
        CreateMonitorRequest request = new CreateMonitorRequest(
                "  API Pagos  ",
                "HTTPS://API.Pagos.com:443/health",
                60,
                3000,
                200
        );
        Monitor persisted = Monitor.builder()
                .id("mon-1")
                .name("API Pagos")
                .url("https://api.pagos.com/health")
                .intervalSeconds(60)
                .timeoutMs(3000)
                .expectedStatusCode(200)
                .active(true)
                .lastStatus(MonitorStatus.PENDING)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();

        when(ssrfProtectionGuard.verifyAllowed("https://api.pagos.com/health")).thenReturn(Mono.empty());
        when(monitorRepository.save(any(Monitor.class))).thenReturn(Mono.just(persisted));

        StepVerifier.create(monitorService.create(request))
                .assertNext(response -> {
                    assertThat(response.id()).isEqualTo("mon-1");
                    assertThat(response.name()).isEqualTo("API Pagos");
                    assertThat(response.url()).isEqualTo("https://api.pagos.com/health");
                    assertThat(response.active()).isTrue();
                    assertThat(response.lastStatus()).isEqualTo(MonitorStatus.PENDING);
                    assertThat(response.createdAt()).isEqualTo(FIXED_NOW);
                })
                .verifyComplete();
    }

    @Test
    void shouldRejectInvalidProtocolWhenCreatingMonitor() {
        CreateMonitorRequest request = new CreateMonitorRequest("FTP", "ftp://example.com", 60, 2000, 200);

        StepVerifier.create(monitorService.create(request))
                .expectError(InvalidUrlException.class)
                .verify();

        verifyNoInteractions(ssrfProtectionGuard, monitorRepository);
    }

    @Test
    void shouldFailFastWhenSsrfGuardBlocksUrlOnCreate() {
        CreateMonitorRequest request = new CreateMonitorRequest("Metadata", "http://169.254.169.254/latest", 60, 2000, 200);
        when(ssrfProtectionGuard.verifyAllowed("http://169.254.169.254/latest"))
                .thenReturn(Mono.error(new InvalidUrlException("Destino bloqueado por política de seguridad SSRF")));

        StepVerifier.create(monitorService.create(request))
                .expectError(InvalidUrlException.class)
                .verify();

        verifyNoInteractions(monitorRepository);
    }

    @Test
    void shouldMapDuplicateKeyExceptionToConflictOnCreate() {
        CreateMonitorRequest request = new CreateMonitorRequest("API", "https://api.example.com", 60, 2000, 200);
        when(ssrfProtectionGuard.verifyAllowed("https://api.example.com")).thenReturn(Mono.empty());
        when(monitorRepository.save(any(Monitor.class))).thenReturn(Mono.error(new DuplicateKeyException("dup")));

        StepVerifier.create(monitorService.create(request))
                .expectError(DuplicateResourceException.class)
                .verify();
    }

    @Test
    void shouldListMonitorsOrderedByCreatedAtDescAndServeSubsequentReadsFromCache() {
        Monitor newer = Monitor.builder().id("m2").name("New").url("https://b.com").createdAt(FIXED_NOW).build();
        Monitor older = Monitor.builder().id("m1").name("Old").url("https://a.com").createdAt(FIXED_NOW.minusSeconds(10)).build();

        when(monitorRepository.findAllByOrderByCreatedAtDesc()).thenReturn(Flux.just(newer, older));

        StepVerifier.create(monitorService.findAll())
                .assertNext(first -> assertThat(first.id()).isEqualTo("m2"))
                .assertNext(second -> assertThat(second.id()).isEqualTo("m1"))
                .verifyComplete();

        StepVerifier.create(monitorService.findAll())
                .assertNext(first -> assertThat(first.id()).isEqualTo("m2"))
                .assertNext(second -> assertThat(second.id()).isEqualTo("m1"))
                .verifyComplete();

        verify(monitorRepository, times(1)).findAllByOrderByCreatedAtDesc();
    }

    @Test
    void shouldReturnFreshDataImmediatelyAfterUpdateWithoutServingStaleCache() {
        Monitor initial = Monitor.builder()
                .id("mon-1")
                .name("Nombre Viejo")
                .url("https://viejo.com")
                .intervalSeconds(60)
                .timeoutMs(3000)
                .expectedStatusCode(200)
                .active(true)
                .lastStatus(MonitorStatus.UP)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();

        Monitor updated = Monitor.builder()
                .id("mon-1")
                .name("Nombre Nuevo")
                .url("https://nuevo.com")
                .intervalSeconds(30)
                .timeoutMs(2000)
                .expectedStatusCode(200)
                .active(true)
                .lastStatus(MonitorStatus.UP)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();

        when(monitorRepository.findById("mon-1")).thenReturn(Mono.just(initial));
        when(monitorRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(Flux.just(initial))
                .thenReturn(Flux.just(updated));
        when(ssrfProtectionGuard.verifyAllowed("https://nuevo.com")).thenReturn(Mono.empty());
        when(monitorRepository.updateMonitorFields("mon-1", "Nombre Nuevo", "https://nuevo.com", 30, 2000, 200, FIXED_NOW))
                .thenReturn(Mono.just(updated));

        StepVerifier.create(monitorService.findById("mon-1"))
                .assertNext(res -> assertThat(res.name()).isEqualTo("Nombre Viejo"))
                .verifyComplete();
        StepVerifier.create(monitorService.findAll())
                .assertNext(res -> assertThat(res.name()).isEqualTo("Nombre Viejo"))
                .verifyComplete();

        StepVerifier.create(monitorService.update("mon-1",
                        new UpdateMonitorRequest("Nombre Nuevo", "https://nuevo.com", 30, 2000, 200)))
                .assertNext(res -> assertThat(res.name()).isEqualTo("Nombre Nuevo"))
                .verifyComplete();

        StepVerifier.create(monitorService.findById("mon-1"))
                .assertNext(res -> assertThat(res.name()).isEqualTo("Nombre Nuevo"))
                .verifyComplete();
        StepVerifier.create(monitorService.findAll())
                .assertNext(res -> assertThat(res.name()).isEqualTo("Nombre Nuevo"))
                .verifyComplete();

        verify(monitorRepository, times(1)).findById("mon-1");
        verify(monitorRepository, times(2)).findAllByOrderByCreatedAtDesc();
    }

    @Test
    void shouldReturnNotFoundWhenFindingMissingMonitor() {
        when(monitorRepository.findById("missing")).thenReturn(Mono.empty());

        StepVerifier.create(monitorService.findById("missing"))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void shouldUpdateMonitorAtomicallyInSingleRoundTrip() {
        UpdateMonitorRequest request = new UpdateMonitorRequest("Nuevo", "https://nuevo.com/v2", 120, 5000, 204);
        Monitor updated = Monitor.builder()
                .id("mon-1")
                .name("Nuevo")
                .url("https://nuevo.com/v2")
                .intervalSeconds(120)
                .timeoutMs(5000)
                .expectedStatusCode(204)
                .active(true)
                .lastStatus(MonitorStatus.UP)
                .updatedAt(FIXED_NOW)
                .build();

        when(ssrfProtectionGuard.verifyAllowed("https://nuevo.com/v2")).thenReturn(Mono.empty());
        when(monitorRepository.updateMonitorFields("mon-1", "Nuevo", "https://nuevo.com/v2", 120, 5000, 204, FIXED_NOW))
                .thenReturn(Mono.just(updated));

        StepVerifier.create(monitorService.update("mon-1", request))
                .assertNext(response -> {
                    assertThat(response.name()).isEqualTo("Nuevo");
                    assertThat(response.expectedStatusCode()).isEqualTo(204);
                    assertThat(response.lastStatus()).isEqualTo(MonitorStatus.UP);
                })
                .verifyComplete();
    }

    @Test
    void shouldMapDuplicateKeyExceptionToConflictOnUpdate() {
        UpdateMonitorRequest request = new UpdateMonitorRequest("Nuevo", "https://taken.com", 120, 5000, 200);
        when(ssrfProtectionGuard.verifyAllowed("https://taken.com")).thenReturn(Mono.empty());
        when(monitorRepository.updateMonitorFields("mon-1", "Nuevo", "https://taken.com", 120, 5000, 200, FIXED_NOW))
                .thenReturn(Mono.error(new DuplicateKeyException("dup")));

        StepVerifier.create(monitorService.update("mon-1", request))
                .expectError(DuplicateResourceException.class)
                .verify();
    }

    @Test
    void shouldFailFastWhenSsrfGuardBlocksUrlOnUpdate() {
        UpdateMonitorRequest request = new UpdateMonitorRequest("Local", "http://127.0.0.1:8080", 120, 5000, 200);
        when(ssrfProtectionGuard.verifyAllowed("http://127.0.0.1:8080"))
                .thenReturn(Mono.error(new InvalidUrlException("Destino bloqueado por política de seguridad SSRF")));

        StepVerifier.create(monitorService.update("mon-1", request))
                .expectError(InvalidUrlException.class)
                .verify();

        verifyNoInteractions(monitorRepository);
    }

    @Test
    void shouldToggleMonitorActiveStateAtomically() {
        Monitor toggled = Monitor.builder()
                .id("mon-1")
                .name("API")
                .url("https://api.com")
                .active(false)
                .updatedAt(FIXED_NOW)
                .build();

        when(monitorRepository.toggleActive("mon-1", FIXED_NOW)).thenReturn(Mono.just(toggled));

        StepVerifier.create(monitorService.toggle("mon-1"))
                .assertNext(response -> assertThat(response.active()).isFalse())
                .verifyComplete();
    }

    @Test
    void shouldReturnNotFoundWhenTogglingMissingMonitor() {
        when(monitorRepository.toggleActive("missing", FIXED_NOW)).thenReturn(Mono.empty());

        StepVerifier.create(monitorService.toggle("missing"))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void shouldRemoveMonitorAtomicallyBeforeBulkDeletingCheckResultsAndEvictCache() {
        Monitor existing = Monitor.builder().id("mon-1").name("API").url("https://api.com").build();
        when(monitorRepository.findById("mon-1")).thenReturn(Mono.just(existing)).thenReturn(Mono.empty());
        when(monitorRepository.findAndRemoveById("mon-1")).thenReturn(Mono.just(existing));
        when(checkResultRepository.deleteAllByMonitorId("mon-1")).thenReturn(Mono.empty());

        StepVerifier.create(monitorService.findById("mon-1"))
                .assertNext(res -> assertThat(res.id()).isEqualTo("mon-1"))
                .verifyComplete();

        StepVerifier.create(monitorService.delete("mon-1"))
                .verifyComplete();

        StepVerifier.create(monitorService.findById("mon-1"))
                .expectError(ResourceNotFoundException.class)
                .verify();

        InOrder order = inOrder(monitorRepository, checkResultRepository);
        order.verify(monitorRepository).findAndRemoveById("mon-1");
        order.verify(checkResultRepository).deleteAllByMonitorId("mon-1");
    }

    @Test
    void shouldReturnNotFoundWhenDeletingMissingMonitorWithoutTouchingCheckResults() {
        when(monitorRepository.findAndRemoveById("missing")).thenReturn(Mono.empty());

        StepVerifier.create(monitorService.delete("missing"))
                .expectError(ResourceNotFoundException.class)
                .verify();

        verifyNoInteractions(checkResultRepository);
    }
}
