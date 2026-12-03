package com.pulsecheck.repository;

import com.pulsecheck.entity.CheckResult;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface CheckResultRepository extends ReactiveMongoRepository<CheckResult, String> {

    Flux<CheckResult> findByMonitorIdOrderByCheckedAtDesc(String monitorId, Pageable pageable);

    Mono<Void> deleteAllByMonitorId(String monitorId);
}
