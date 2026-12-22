package com.pulsecheck.service.cache;

import com.pulsecheck.config.CacheProperties;
import com.pulsecheck.dto.response.CheckResultResponse;
import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.entity.MonitorStatus;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.reactivestreams.Publisher;
import org.springframework.data.redis.core.ReactiveSetOperations;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MonitorCacheStoresTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");

    @Test
    void inMemoryCacheShouldExpireEntriesAfterTtlAndEvictImmediatelyOnMutationsAndChecks() {
        MutableClock clock = new MutableClock(NOW);
        InMemoryMonitorCacheStore store = new InMemoryMonitorCacheStore(new CacheProperties(true, 60L, 30L), clock);

        MonitorResponse initial = sampleMonitor("mon-1", "Viejo", MonitorStatus.PENDING);
        HistorySummaryResponse history50 = new HistorySummaryResponse("mon-1", 100.0, 40L, 1, List.of());
        HistorySummaryResponse history100 = new HistorySummaryResponse("mon-1", 95.0, 50L, 20, List.of());

        StepVerifier.create(store.putAllMonitors(List.of(initial))).verifyComplete();
        StepVerifier.create(store.putMonitor(initial)).verifyComplete();
        StepVerifier.create(store.putHistory("mon-1", 50, history50)).verifyComplete();
        StepVerifier.create(store.putHistory("mon-1", 100, history100)).verifyComplete();

        StepVerifier.create(store.getAllMonitors())
                .assertNext(list -> assertThat(list).containsExactly(initial))
                .verifyComplete();
        StepVerifier.create(store.getMonitorById("mon-1"))
                .expectNext(initial)
                .verifyComplete();

        MonitorResponse updated = sampleMonitor("mon-1", "Actualizado", MonitorStatus.UP);
        StepVerifier.create(store.evictOnMonitorMutation(updated)).verifyComplete();

        StepVerifier.create(store.getAllMonitors()).verifyComplete();
        StepVerifier.create(store.getMonitorById("mon-1"))
                .assertNext(cached -> assertThat(cached.name()).isEqualTo("Actualizado"))
                .verifyComplete();

        StepVerifier.create(store.evictOnCheckRecorded("mon-1")).verifyComplete();
        StepVerifier.create(store.getMonitorById("mon-1")).verifyComplete();
        StepVerifier.create(store.getHistory("mon-1", 50)).verifyComplete();
        StepVerifier.create(store.getHistory("mon-1", 100)).verifyComplete();

        StepVerifier.create(store.putMonitor(updated)).verifyComplete();
        clock.advanceSeconds(61);
        StepVerifier.create(store.getMonitorById("mon-1")).verifyComplete();

        StepVerifier.create(store.putAllMonitors(List.of(updated))).verifyComplete();
        clock.advanceSeconds(61);
        StepVerifier.create(store.getAllMonitors()).verifyComplete();

        StepVerifier.create(store.putHistory("mon-1", 50, history50)).verifyComplete();
        StepVerifier.create(store.getHistory("mon-1", 50))
                .assertNext(loaded -> assertThat(loaded.uptimePercentage()).isEqualTo(100.0))
                .verifyComplete();
        clock.advanceSeconds(31);
        StepVerifier.create(store.getHistory("mon-1", 50)).verifyComplete();

        StepVerifier.create(store.evictOnMonitorDeleted("mon-1")).verifyComplete();
        StepVerifier.create(store.getMonitorById("mon-1")).verifyComplete();

        InMemoryMonitorCacheStore disabledStore =
                new InMemoryMonitorCacheStore(new CacheProperties(false, 60L, 30L), clock);
        StepVerifier.create(disabledStore.putAllMonitors(List.of(initial))).verifyComplete();
        StepVerifier.create(disabledStore.putMonitor(initial)).verifyComplete();
        StepVerifier.create(disabledStore.putHistory("mon-1", 50, history50)).verifyComplete();
        StepVerifier.create(disabledStore.getAllMonitors()).verifyComplete();
        StepVerifier.create(disabledStore.getMonitorById("mon-1")).verifyComplete();
        StepVerifier.create(disabledStore.getHistory("mon-1", 50)).verifyComplete();
        StepVerifier.create(disabledStore.evictOnMonitorMutation(updated)).verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisCacheShouldSerializeDeserializeEvictViaHistoryIndexSetAndFallbackOnError() {
        ReactiveStringRedisTemplate redisTemplate = Mockito.mock(ReactiveStringRedisTemplate.class);
        ReactiveValueOperations<String, String> valueOps = Mockito.mock(ReactiveValueOperations.class);
        ReactiveSetOperations<String, String> setOps = Mockito.mock(ReactiveSetOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        ObjectMapper mapper = JsonMapper.builder().build();
        RedisMonitorCacheStore store = new RedisMonitorCacheStore(
                redisTemplate,
                new CacheProperties(true, 60L, 30L),
                mapper
        );

        MonitorResponse monitor = sampleMonitor("mon-1", "API Core", MonitorStatus.UP);
        String json = mapper.writeValueAsString(monitor);
        when(valueOps.set(eq("cache:monitors:id:mon-1"), any(), eq(Duration.ofSeconds(60)))).thenReturn(Mono.just(true));
        when(valueOps.get("cache:monitors:id:mon-1")).thenReturn(Mono.just(json));

        StepVerifier.create(store.putMonitor(monitor)).verifyComplete();
        StepVerifier.create(store.getMonitorById("mon-1"))
                .assertNext(loaded -> {
                    assertThat(loaded.id()).isEqualTo("mon-1");
                    assertThat(loaded.name()).isEqualTo("API Core");
                    assertThat(loaded.lastStatus()).isEqualTo(MonitorStatus.UP);
                })
                .verifyComplete();

        HistorySummaryResponse history = new HistorySummaryResponse(
                "mon-1",
                99.0,
                32L,
                1,
                List.of(new CheckResultResponse("c1", "mon-1", MonitorStatus.UP, 200, 32L, null, NOW))
        );
        when(valueOps.set(eq("cache:monitors:history:mon-1:50"), any(), eq(Duration.ofSeconds(30)))).thenReturn(Mono.just(true));
        when(setOps.add("cache:monitors:history-keys:mon-1", "cache:monitors:history:mon-1:50")).thenReturn(Mono.just(1L));
        when(redisTemplate.expire("cache:monitors:history-keys:mon-1", Duration.ofSeconds(40))).thenReturn(Mono.just(true));

        StepVerifier.create(store.putHistory("mon-1", 50, history)).verifyComplete();

        when(setOps.members("cache:monitors:history-keys:mon-1"))
                .thenReturn(Flux.just("cache:monitors:history:mon-1:50"));
        when(redisTemplate.delete(any(Publisher.class))).thenReturn(Mono.just(4L));

        StepVerifier.create(store.evictOnCheckRecorded("mon-1")).verifyComplete();
        verify(setOps).members("cache:monitors:history-keys:mon-1");

        when(valueOps.get("cache:monitors:all")).thenReturn(Mono.error(new RuntimeException("Redis timeout")));
        StepVerifier.create(store.getAllMonitors()).verifyComplete();

        String allJson = mapper.writeValueAsString(List.of(monitor));
        when(valueOps.set(eq("cache:monitors:all"), eq(allJson), eq(Duration.ofSeconds(60)))).thenReturn(Mono.just(true));
        when(valueOps.get("cache:monitors:all")).thenReturn(Mono.just(allJson));
        StepVerifier.create(store.putAllMonitors(List.of(monitor))).verifyComplete();
        StepVerifier.create(store.getAllMonitors())
                .assertNext(items -> assertThat(items).hasSize(1))
                .verifyComplete();

        String historyJson = mapper.writeValueAsString(history);
        when(valueOps.get("cache:monitors:history:mon-1:50")).thenReturn(Mono.just(historyJson));
        StepVerifier.create(store.getHistory("mon-1", 50))
                .assertNext(loaded -> assertThat(loaded.monitorId()).isEqualTo("mon-1"))
                .verifyComplete();

        when(redisTemplate.delete("cache:monitors:all")).thenReturn(Mono.just(1L));
        StepVerifier.create(store.evictOnMonitorMutation(monitor)).verifyComplete();
        verify(redisTemplate).delete("cache:monitors:all");

        StepVerifier.create(store.evictOnMonitorDeleted("mon-1")).verifyComplete();
        StepVerifier.create(store.evictOnMonitorDeleted(null)).verifyComplete();

        RedisMonitorCacheStore disabledRedis = new RedisMonitorCacheStore(
                redisTemplate,
                new CacheProperties(false, 60L, 30L),
                mapper
        );
        when(redisTemplate.delete("cache:monitors:id:mon-1")).thenReturn(Mono.just(1L));
        StepVerifier.create(disabledRedis.getAllMonitors()).verifyComplete();
        StepVerifier.create(disabledRedis.putAllMonitors(List.of(monitor))).verifyComplete();
        StepVerifier.create(disabledRedis.getMonitorById("mon-1")).verifyComplete();
        StepVerifier.create(disabledRedis.putMonitor(monitor)).verifyComplete();
        StepVerifier.create(disabledRedis.getHistory("mon-1", 50)).verifyComplete();
        StepVerifier.create(disabledRedis.putHistory("mon-1", 50, history)).verifyComplete();
        StepVerifier.create(disabledRedis.evictOnMonitorMutation(monitor)).verifyComplete();
        verify(redisTemplate).delete("cache:monitors:id:mon-1");
    }

    private MonitorResponse sampleMonitor(String id, String name, MonitorStatus status) {
        return new MonitorResponse(
                id,
                name,
                "https://api.example.com",
                60,
                3000,
                200,
                true,
                status,
                40L,
                NOW,
                NOW,
                NOW
        );
    }

    private static final class MutableClock extends Clock {

        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advanceSeconds(long seconds) {
            current.updateAndGet(instant -> instant.plusSeconds(seconds));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
