package com.pulsecheck.service.impl;

import com.pulsecheck.config.SseProperties;
import com.pulsecheck.dto.response.MonitorCheckEvent;
import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.exception.TooManyStreamSubscribersException;
import com.pulsecheck.mapper.CheckResultMapper;
import com.pulsecheck.service.MonitorStreamService;
import com.pulsecheck.service.event.CheckResultEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorStreamServiceImpl implements MonitorStreamService, CheckResultEventPublisher {

    static final String EVENT_NAME = "monitor-check";
    static final String HEARTBEAT_COMMENT = "heartbeat";

    private final CheckResultMapper checkResultMapper;
    private final SseProperties sseProperties;

    private final Sinks.Many<MonitorCheckEvent> sink = Sinks.many().multicast().directBestEffort();
    private final AtomicInteger activeSubscribers = new AtomicInteger(0);

    @Override
    public void publish(CheckResult checkResult) {
        if (checkResult == null) {
            return;
        }
        MonitorCheckEvent event = checkResultMapper.toEvent(checkResult);
        Sinks.EmitResult emitResult = sink.tryEmitNext(event);
        if (emitResult.isFailure() && emitResult != Sinks.EmitResult.FAIL_ZERO_SUBSCRIBER) {
            log.warn("No se pudo emitir evento SSE para el monitor {}: {}", event.monitorId(), emitResult);
        }
    }

    @Override
    public Flux<ServerSentEvent<MonitorCheckEvent>> subscribe() {
        return Flux.defer(() -> {
            if (!tryAcquireSlot()) {
                return Flux.error(new TooManyStreamSubscribersException(
                        "Se alcanzó el límite máximo de conexiones SSE simultáneas"
                ));
            }

            Flux<ServerSentEvent<MonitorCheckEvent>> checkEvents = sink.asFlux()
                    .map(event -> ServerSentEvent.<MonitorCheckEvent>builder()
                            .event(EVENT_NAME)
                            .data(event)
                            .build());

            Flux<ServerSentEvent<MonitorCheckEvent>> heartbeats = Flux.interval(
                            Duration.ofSeconds(sseProperties.heartbeatSeconds())
                    )
                    .map(tick -> ServerSentEvent.<MonitorCheckEvent>builder()
                            .comment(HEARTBEAT_COMMENT)
                            .build());

            return Flux.merge(checkEvents, heartbeats)
                    .doFinally(signalType -> activeSubscribers.decrementAndGet());
        });
    }

    public int getActiveSubscriberCount() {
        return activeSubscribers.get();
    }

    private boolean tryAcquireSlot() {
        while (true) {
            int current = activeSubscribers.get();
            if (current >= sseProperties.maxSubscribers()) {
                return false;
            }
            if (activeSubscribers.compareAndSet(current, current + 1)) {
                return true;
            }
        }
    }
}
