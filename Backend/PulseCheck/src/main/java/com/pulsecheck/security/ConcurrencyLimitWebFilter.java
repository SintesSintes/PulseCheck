package com.pulsecheck.security;

import com.pulsecheck.config.ConcurrencyProperties;
import lombok.RequiredArgsConstructor;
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

import java.net.URI;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;

@RequiredArgsConstructor
public class ConcurrencyLimitWebFilter implements WebFilter, Ordered {

    public static final int FILTER_ORDER = -90;
    private static final String RETRY_AFTER_SECONDS = "1";

    private final ConcurrencyProperties concurrencyProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final AtomicInteger inFlightRequests = new AtomicInteger(0);

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!concurrencyProperties.enabled() || isExcluded(exchange)) {
            return chain.filter(exchange);
        }

        return Mono.defer(() -> {
            if (!tryAcquireSlot()) {
                return writeServiceUnavailable(exchange);
            }
            return chain.filter(exchange)
                    .doFinally(signalType -> inFlightRequests.decrementAndGet());
        });
    }

    int currentInFlight() {
        return inFlightRequests.get();
    }

    private boolean tryAcquireSlot() {
        int maxAllowed = concurrencyProperties.maxInFlightRequests();
        while (true) {
            int current = inFlightRequests.get();
            if (current >= maxAllowed) {
                return false;
            }
            if (inFlightRequests.compareAndSet(current, current + 1)) {
                return true;
            }
        }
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

    private Mono<Void> writeServiceUnavailable(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "El servidor alcanzó el límite máximo de peticiones concurrentes. Intente nuevamente en unos instantes"
        );
        problem.setTitle("Capacidad temporalmente agotada");
        problem.setType(URI.create("https://pulsecheck.dev/errors/concurrency-limit-exceeded"));
        problem.setInstance(URI.create(exchange.getRequest().getPath().value()));
        problem.setProperty("timestamp", clock.instant());

        byte[] bytes = objectMapper.writeValueAsBytes(problem);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
