package com.pulsecheck.repository;

import com.pulsecheck.entity.CheckResult;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface CheckResultRepository extends ReactiveMongoRepository<CheckResult, String> {

    Mono<Void> deleteAllByMonitorId(String monitorId);
}
