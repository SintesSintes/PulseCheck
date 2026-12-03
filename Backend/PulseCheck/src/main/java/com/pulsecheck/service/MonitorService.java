package com.pulsecheck.service;

import com.pulsecheck.dto.request.CreateMonitorRequest;
import com.pulsecheck.dto.request.UpdateMonitorRequest;
import com.pulsecheck.dto.response.MonitorResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface MonitorService {

    Mono<MonitorResponse> create(CreateMonitorRequest request);

    Flux<MonitorResponse> findAll();

    Mono<MonitorResponse> findById(String id);

    Mono<MonitorResponse> update(String id, UpdateMonitorRequest request);

    Mono<MonitorResponse> toggle(String id);

    Mono<Void> delete(String id);
}
