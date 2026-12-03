package com.pulsecheck.service;

import com.pulsecheck.entity.CheckResult;
import reactor.core.publisher.Flux;

public interface HealthCheckEngineService {

    Flux<CheckResult> executeTick();
}
