package com.pulsecheck.repository;

import com.pulsecheck.entity.Monitor;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface MonitorRepository extends ReactiveMongoRepository<Monitor, String>, MonitorCustomRepository {

    Flux<Monitor> findAllByOrderByCreatedAtDesc();

    Flux<Monitor> findByActiveTrue();

    Mono<Boolean> existsByUrl(String url);

    Mono<Boolean> existsByUrlAndIdNot(String url, String id);
}
