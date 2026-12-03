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
    private final Clock clock;

    @Override
    public Mono<MonitorResponse> create(CreateMonitorRequest request) {
        return normalizeUrlReactive(request.url())
                .flatMap(normalizedUrl -> monitorRepository.existsByUrl(normalizedUrl)
                        .flatMap(exists -> {
                            if (Boolean.TRUE.equals(exists)) {
                                return Mono.error(duplicateUrlException(normalizedUrl));
                            }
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
                        }))
                .map(monitorMapper::toResponse);
    }

    @Override
    public Flux<MonitorResponse> findAll() {
        return monitorRepository.findAllByOrderByCreatedAtDesc()
                .map(monitorMapper::toResponse);
    }

    @Override
    public Mono<MonitorResponse> findById(String id) {
        return monitorRepository.findById(id)
                .switchIfEmpty(Mono.error(notFoundException(id)))
                .map(monitorMapper::toResponse);
    }

    @Override
    public Mono<MonitorResponse> update(String id, UpdateMonitorRequest request) {
        return normalizeUrlReactive(request.url())
                .flatMap(normalizedUrl -> monitorRepository.existsByUrlAndIdNot(normalizedUrl, id)
                        .flatMap(exists -> {
                            if (Boolean.TRUE.equals(exists)) {
                                return Mono.error(duplicateUrlException(normalizedUrl));
                            }
                            return monitorRepository.updateMonitorFields(
                                            id,
                                            request.name().trim(),
                                            normalizedUrl,
                                            request.intervalSeconds(),
                                            request.timeoutMs(),
                                            request.expectedStatusCode(),
                                            clock.instant()
                                    )
                                    .switchIfEmpty(Mono.error(notFoundException(id)))
                                    .onErrorMap(DuplicateKeyException.class, ex -> duplicateUrlException(normalizedUrl));
                        }))
                .map(monitorMapper::toResponse);
    }

    @Override
    public Mono<MonitorResponse> toggle(String id) {
        return monitorRepository.toggleActive(id, clock.instant())
                .switchIfEmpty(Mono.error(notFoundException(id)))
                .map(monitorMapper::toResponse);
    }

    @Override
    public Mono<Void> delete(String id) {
        return monitorRepository.findById(id)
                .switchIfEmpty(Mono.error(notFoundException(id)))
                .flatMap(monitor -> checkResultRepository.deleteAllByMonitorId(monitor.getId())
                        .then(monitorRepository.deleteById(monitor.getId())));
    }

    private Mono<String> normalizeUrlReactive(String rawUrl) {
        return Mono.fromCallable(() -> UrlValidatorUtil.validateAndNormalize(rawUrl));
    }

    private DuplicateResourceException duplicateUrlException(String url) {
        return new DuplicateResourceException("Ya existe un monitor registrado para la URL: " + url);
    }

    private ResourceNotFoundException notFoundException(String id) {
        return new ResourceNotFoundException("No se encontró el monitor con id: " + id);
    }
}
