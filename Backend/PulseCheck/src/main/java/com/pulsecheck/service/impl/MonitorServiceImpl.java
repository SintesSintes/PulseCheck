package com.pulsecheck.service.impl;

import com.pulsecheck.dto.request.CreateMonitorRequest;
import com.pulsecheck.dto.request.UpdateMonitorRequest;
import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.exception.DuplicateResourceException;
import com.pulsecheck.exception.ResourceNotFoundException;
import com.pulsecheck.mapper.MonitorMapper;
import com.pulsecheck.repository.CheckResultRepository;
import com.pulsecheck.repository.MonitorRepository;
import com.pulsecheck.service.MonitorService;
import com.pulsecheck.service.cache.MonitorCacheStore;
import com.pulsecheck.service.engine.SsrfProtectionGuard;
import com.pulsecheck.util.UrlValidatorUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class MonitorServiceImpl implements MonitorService {

    private final MonitorRepository monitorRepository;
    private final CheckResultRepository checkResultRepository;
    private final MonitorMapper monitorMapper;
    private final SsrfProtectionGuard ssrfProtectionGuard;
    private final MonitorCacheStore monitorCacheStore;
    private final Clock clock;

    @Override
    public Mono<MonitorResponse> create(CreateMonitorRequest request) {
        return validateAndAuthorizeUrl(request.url())
                .flatMap(normalizedUrl -> {
                    Monitor monitor = Monitor.createNew(
                            request.name(),
                            normalizedUrl,
                            request.intervalSeconds(),
                            request.timeoutMs(),
                            request.expectedStatusCode(),
                            clock.instant()
                    );
                    return monitorRepository.save(monitor)
                            .onErrorMap(DuplicateKeyException.class, ex -> duplicateUrlException(normalizedUrl));
                })
                .map(monitorMapper::toResponse)
                .flatMap(response -> monitorCacheStore.evictOnMonitorMutation(response).thenReturn(response));
    }

    @Override
    public Flux<MonitorResponse> findAll() {
        return monitorCacheStore.getAllMonitors()
                .switchIfEmpty(Mono.defer(() -> monitorRepository.findAllByOrderByCreatedAtDesc()
                        .map(monitorMapper::toResponse)
                        .collectList()
                        .flatMap(monitors -> monitorCacheStore.putAllMonitors(monitors).thenReturn(monitors))))
                .flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<MonitorResponse> findById(String id) {
        return monitorCacheStore.getMonitorById(id)
                .switchIfEmpty(Mono.defer(() -> monitorRepository.findById(id)
                        .switchIfEmpty(Mono.error(notFoundException(id)))
                        .map(monitorMapper::toResponse)
                        .flatMap(response -> monitorCacheStore.putMonitor(response).thenReturn(response))));
    }

    @Override
    public Mono<MonitorResponse> update(String id, UpdateMonitorRequest request) {
        return validateAndAuthorizeUrl(request.url())
                .flatMap(normalizedUrl -> monitorRepository.updateMonitorFields(
                                id,
                                request.name().trim(),
                                normalizedUrl,
                                request.intervalSeconds(),
                                request.timeoutMs(),
                                request.expectedStatusCode(),
                                clock.instant()
                        )
                        .switchIfEmpty(Mono.error(notFoundException(id)))
                        .onErrorMap(DuplicateKeyException.class, ex -> duplicateUrlException(normalizedUrl)))
                .map(monitorMapper::toResponse)
                .flatMap(response -> monitorCacheStore.evictOnMonitorMutation(response).thenReturn(response));
    }

    @Override
    public Mono<MonitorResponse> toggle(String id) {
        return monitorRepository.toggleActive(id, clock.instant())
                .switchIfEmpty(Mono.error(notFoundException(id)))
                .map(monitorMapper::toResponse)
                .flatMap(response -> monitorCacheStore.evictOnMonitorMutation(response).thenReturn(response));
    }

    @Override
    public Mono<Void> delete(String id) {
        return monitorRepository.findAndRemoveById(id)
                .switchIfEmpty(Mono.error(notFoundException(id)))
                .flatMap(removedMonitor -> checkResultRepository.deleteAllByMonitorId(removedMonitor.getId())
                        .then(Mono.defer(() -> monitorCacheStore.evictOnMonitorDeleted(removedMonitor.getId()))));
    }

    private Mono<String> validateAndAuthorizeUrl(String rawUrl) {
        return Mono.fromCallable(() -> UrlValidatorUtil.validateAndNormalize(rawUrl))
                .flatMap(normalizedUrl -> ssrfProtectionGuard.verifyAllowed(normalizedUrl)
                        .thenReturn(normalizedUrl));
    }

    private DuplicateResourceException duplicateUrlException(String url) {
        return new DuplicateResourceException("Ya existe un monitor registrado para la URL: " + url);
    }

    private ResourceNotFoundException notFoundException(String id) {
        return new ResourceNotFoundException("No se encontró el monitor con id: " + id);
    }
}
