package com.pulsecheck.service;

import com.pulsecheck.entity.Monitor;
import com.pulsecheck.service.engine.HealthCheckOutcome;
import reactor.core.publisher.Mono;

public interface HealthCheckClient {

    Mono<HealthCheckOutcome> executeCheck(Monitor monitor);
}
