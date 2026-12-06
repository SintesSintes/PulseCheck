package com.pulsecheck.security.store;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(name = "pulsecheck.infrastructure.token-store", havingValue = "redis")
@RequiredArgsConstructor
public class RedisRateLimiterStore implements RateLimiterStore {

    private static final String KEY_PREFIX = "ratelimit:";
    private static final DefaultRedisScript<List> INCREMENT_WINDOW_SCRIPT = buildScript();

    private final ReactiveStringRedisTemplate redisTemplate;

    @Override
    public Mono<RateLimitDecision> tryConsume(String bucketKey, int maxRequests, Duration window) {
        String redisKey = KEY_PREFIX + bucketKey;
        long windowMillis = Math.max(1000L, window.toMillis());

        return redisTemplate.execute(INCREMENT_WINDOW_SCRIPT, List.of(redisKey), List.of(String.valueOf(windowMillis)))
                .next()
                .map(result -> toDecision(result, maxRequests, windowMillis))
                .switchIfEmpty(Mono.fromSupplier(() -> fallbackAllow(maxRequests, window)))
                .onErrorResume(ex -> {
                    log.warn("Fallo al evaluar rate limit en Redis para la clave {}: {}", bucketKey, ex.getMessage());
                    return Mono.just(fallbackAllow(maxRequests, window));
                });
    }

    private RateLimitDecision toDecision(List<?> rawResult, int maxRequests, long windowMillis) {
        if (rawResult == null || rawResult.size() < 2) {
            return new RateLimitDecision(true, maxRequests, Math.max(0, maxRequests - 1), Math.max(1L, windowMillis / 1000L));
        }

        long currentCount = toLong(rawResult.get(0), 1L);
        long pttlMillis = Math.max(1L, toLong(rawResult.get(1), windowMillis));
        long retryAfterSeconds = Math.max(1L, (pttlMillis + 999L) / 1000L);
        boolean allowed = currentCount <= maxRequests;
        int remaining = allowed ? (int) Math.max(0L, maxRequests - currentCount) : 0;

        return new RateLimitDecision(allowed, maxRequests, remaining, retryAfterSeconds);
    }

    private long toLong(Object value, long fallback) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private RateLimitDecision fallbackAllow(int maxRequests, Duration window) {
        return new RateLimitDecision(
                true,
                maxRequests,
                Math.max(0, maxRequests - 1),
                Math.max(1L, window.toSeconds())
        );
    }

    private static DefaultRedisScript<List> buildScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setScriptText(
                "local current = redis.call('INCR', KEYS[1]) " +
                "if current == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end " +
                "local pttl = redis.call('PTTL', KEYS[1]) " +
                "if pttl < 0 then redis.call('PEXPIRE', KEYS[1], ARGV[1]); pttl = tonumber(ARGV[1]) end " +
                "return {current, pttl}"
        );
        script.setResultType(List.class);
        return script;
    }
}
