package com.pulsecheck.service.impl;

import com.pulsecheck.config.SseProperties;
import com.pulsecheck.dto.response.MonitorCheckEvent;
import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.exception.TooManyStreamSubscribersException;
import com.pulsecheck.mapper.CheckResultMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class MonitorStreamServiceImplTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-06T03:00:00Z");

    private MonitorStreamServiceImpl streamService;

    @BeforeEach
    void setUp() {
        streamService = new MonitorStreamServiceImpl(
                new CheckResultMapper(),
                new SseProperties(30L, 2, 30L)
        );
    }

    @Test
    void shouldIgnoreEmissionsSilentlyWhenNoSubscribersAreConnected() {
        CheckResult result = CheckResult.builder()
                .monitorId("mon-1")
                .status(MonitorStatus.UP)
                .httpStatusCode(200)
                .latencyMs(30L)
                .checkedAt(FIXED_NOW)
                .build();

        streamService.publish(result);
        assertThat(streamService.getActiveSubscriberCount()).isZero();
    }

    @Test
    void shouldBroadcastEventsToMultipleConcurrentSubscribersAndReleaseOnCancel() {
        Flux<ServerSentEvent<MonitorCheckEvent>> firstStream = streamService.subscribe().take(1);
        Flux<ServerSentEvent<MonitorCheckEvent>> secondStream = streamService.subscribe().take(1);

        CheckResult emitted = CheckResult.builder()
                .monitorId("mon-1")
                .status(MonitorStatus.DOWN)
                .httpStatusCode(500)
                .latencyMs(120L)
                .checkedAt(FIXED_NOW)
                .build();

        StepVerifier.create(Flux.zip(firstStream, secondStream))
                .then(() -> {
                    assertThat(streamService.getActiveSubscriberCount()).isEqualTo(2);
                    streamService.publish(emitted);
                })
                .assertNext(tuple -> {
                    ServerSentEvent<MonitorCheckEvent> ev1 = tuple.getT1();
                    ServerSentEvent<MonitorCheckEvent> ev2 = tuple.getT2();
                    assertThat(ev1.event()).isEqualTo("monitor-check");
                    assertThat(ev1.data()).isNotNull();
                    assertThat(ev1.data().monitorId()).isEqualTo("mon-1");
                    assertThat(ev1.data().status()).isEqualTo(MonitorStatus.DOWN);
                    assertThat(ev2.data()).isEqualTo(ev1.data());
                })
                .verifyComplete();

        assertThat(streamService.getActiveSubscriberCount()).isZero();
    }

    @Test
    void shouldEmitHeartbeatCommentEvery30SecondsUsingVirtualTime() {
        StepVerifier.withVirtualTime(() -> streamService.subscribe().take(1))
                .thenAwait(Duration.ofSeconds(30))
                .assertNext(sse -> {
                    assertThat(sse.comment()).isEqualTo("heartbeat");
                    assertThat(sse.data()).isNull();
                })
                .verifyComplete();

        assertThat(streamService.getActiveSubscriberCount()).isZero();
    }

    @Test
    void shouldRejectAdditionalSubscribersWhenMaxSubscribersReachedAndFreeSlotOnCancel() {
        Disposable sub1 = streamService.subscribe().subscribe();
        Disposable sub2 = streamService.subscribe().subscribe();

        assertThat(streamService.getActiveSubscriberCount()).isEqualTo(2);

        StepVerifier.create(streamService.subscribe())
                .expectError(TooManyStreamSubscribersException.class)
                .verify();

        assertThat(streamService.getActiveSubscriberCount()).isEqualTo(2);

        sub1.dispose();
        assertThat(streamService.getActiveSubscriberCount()).isEqualTo(1);

        StepVerifier.create(streamService.subscribe().take(0))
                .verifyComplete();

        sub2.dispose();
        assertThat(streamService.getActiveSubscriberCount()).isZero();
    }
}
