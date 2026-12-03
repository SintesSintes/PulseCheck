package com.pulsecheck.service.engine;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.service.HealthCheckEngineService;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
@ConditionalOnProperty(name = "pulsecheck.engine.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class HealthCheckScheduler {

    private final HealthCheckEngineService healthCheckEngineService;
    private final EngineProperties engineProperties;

    private final AtomicReference<Disposable> subscriptionRef = new AtomicReference<>();

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        Duration tickInterval = Duration.ofMillis(engineProperties.schedulerTickMs());
        Disposable disposable = Flux.interval(tickInterval)
                .onBackpressureDrop()
                .concatMap(tick -> healthCheckEngineService.executeTick()
                        .onErrorResume(ex -> {
                            log.error("Error no controlado en tick {}: {}", tick, ex.getMessage());
                            return Mono.empty();
                        })
                        .then())
                .subscribe();

        Disposable previous = subscriptionRef.getAndSet(disposable);
        if (previous != null) {
            previous.dispose();
        }
        log.info("Motor de health checks iniciado (tick={} ms, concurrencia máxima={})",
                engineProperties.schedulerTickMs(),
                engineProperties.maxConcurrency());
    }

    @PreDestroy
    public void stop() {
        Disposable current = subscriptionRef.getAndSet(null);
        if (current != null && !current.isDisposed()) {
            current.dispose();
            log.info("Motor de health checks detenido");
        }
    }
}
