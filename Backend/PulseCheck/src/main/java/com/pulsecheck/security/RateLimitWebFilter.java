package com.pulsecheck.security;

import com.pulsecheck.config.RateLimitProperties;
import com.pulsecheck.security.store.RateLimiterStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;

@Slf4j
@RequiredArgsConstructor
public class RateLimitWebFilter implements WebFilter, Ordered {

    public static final int FILTER_ORDER = -80;
    public static final String HEADER_RATE_LIMIT_LIMIT = "X-RateLimit-Limit";
    public static final String HEADER_RATE_LIMIT_REMAINING = "X-RateLimit-Remaining";

    private static final Set<String> STRICT_AUTH_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/api/auth/forgot-password",
            "/api/auth/reset-password"
    );
    private static final String STREAM_TICKET_PATH = "/api/monitors/stream-ticket";

    private final RateLimiterStore rateLimiterStore;
    private final RateLimitProperties rateLimitProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!rateLimitProperties.enabled() || isExcluded(exchange)) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getPath().value();
        if (!path.startsWith("/api/")) {
            return chain.filter(exchange);
        }

        BucketPolicy policy = resolvePolicy(path);
        String clientIp = resolveClientIp(exchange);
        String bucketKey = policy.tier() + ":" + clientIp;
        Duration window = Duration.ofSeconds(rateLimitProperties.windowSeconds());

        return rateLimiterStore.tryConsume(bucketKey, policy.maxRequests(), window)
                .flatMap(decision -> {
                    ServerHttpResponse response = exchange.getResponse();
                    response.getHeaders().set(HEADER_RATE_LIMIT_LIMIT, String.valueOf(decision.limit()));
                    response.getHeaders().set(HEADER_RATE_LIMIT_REMAINING, String.valueOf(decision.remaining()));

                    if (!decision.allowed()) {
                        log.warn(
                                "[SECURITY] Rate limit excedido (tier={}, path={}, clientIp={}, retryAfterSeconds={})",
                                policy.tier(),
                                path,
                                clientIp,
                                decision.retryAfterSeconds()
                        );
                        return writeTooManyRequests(exchange, decision.retryAfterSeconds());
                    }
                    return chain.filter(exchange);
                });
    }

    private boolean isExcluded(ServerWebExchange exchange) {
        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return true;
        }
        String path = exchange.getRequest().getPath().value();
        return "/api/health".equals(path)
                || path.startsWith("/actuator/")
                || "/actuator".equals(path)
                || "/api/monitors/stream".equals(path);
    }

    private BucketPolicy resolvePolicy(String path) {
        if (STRICT_AUTH_PATHS.contains(path)) {
            return new BucketPolicy("auth", rateLimitProperties.authMaxRequests());
        }
        if (STREAM_TICKET_PATH.equals(path)) {
            return new BucketPolicy("stream-ticket", rateLimitProperties.streamTicketMaxRequests());
        }
        return new BucketPolicy("api", rateLimitProperties.apiMaxRequests());
    }

    private String resolveClientIp(ServerWebExchange exchange) {
        InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
        if (remoteAddress == null) {
            return "unknown";
        }
        InetAddress address = remoteAddress.getAddress();
        if (address != null) {
            return address.getHostAddress();
        }
        return remoteAddress.getHostString() != null ? remoteAddress.getHostString() : "unknown";
    }

    private Mono<Void> writeTooManyRequests(ServerWebExchange exchange, long retryAfterSeconds) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS,
                "Se superó el límite de peticiones permitidas. Intente nuevamente en " + retryAfterSeconds + " segundos"
        );
        problem.setTitle("Demasiadas peticiones");
        problem.setType(URI.create("https://pulsecheck.dev/errors/rate-limit-exceeded"));
        problem.setInstance(URI.create(exchange.getRequest().getPath().value()));
        problem.setProperty("timestamp", clock.instant());
        problem.setProperty("retryAfterSeconds", retryAfterSeconds);

        byte[] bytes = objectMapper.writeValueAsBytes(problem);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    private record BucketPolicy(String tier, int maxRequests) {
    }
}
