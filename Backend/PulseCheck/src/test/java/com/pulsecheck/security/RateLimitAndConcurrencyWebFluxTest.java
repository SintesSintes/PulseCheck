package com.pulsecheck.security;

import com.pulsecheck.config.ConcurrencyProperties;
import com.pulsecheck.config.CorsConfig;
import com.pulsecheck.config.CorsProperties;
import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.config.RateLimitProperties;
import com.pulsecheck.config.ResilienceWebFilterConfig;
import com.pulsecheck.config.SseProperties;
import com.pulsecheck.config.TimeConfig;
import com.pulsecheck.controller.HealthController;
import com.pulsecheck.controller.MonitorController;
import com.pulsecheck.controller.MonitorStreamController;
import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.GlobalExceptionHandler;
import com.pulsecheck.security.store.InMemoryRateLimiterStore;
import com.pulsecheck.security.store.InMemorySseTicketStore;
import com.pulsecheck.security.store.InMemoryTokenBlacklistStore;
import com.pulsecheck.service.MonitorHistoryService;
import com.pulsecheck.service.MonitorService;
import com.pulsecheck.service.MonitorStreamService;
import com.pulsecheck.service.impl.SseTicketServiceImpl;
import com.pulsecheck.util.SecureRandomTokenGenerator;
import com.pulsecheck.util.Sha256TokenHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@WebFluxTest(controllers = {
        HealthController.class,
        MonitorStreamController.class,
        MonitorController.class
})
@Import({
        SecurityConfig.class,
        CorsConfig.class,
        ResilienceWebFilterConfig.class,
        TimeConfig.class,
        JwtTokenProvider.class,
        JwtReactiveAuthenticationManager.class,
        BearerTokenServerAuthenticationConverter.class,
        SseTicketReactiveAuthenticationManager.class,
        SseTicketServerAuthenticationConverter.class,
        ProblemDetailAuthenticationEntryPoint.class,
        ProblemDetailAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        InMemoryTokenBlacklistStore.class,
        InMemorySseTicketStore.class,
        InMemoryRateLimiterStore.class,
        SseTicketServiceImpl.class,
        SecureRandomTokenGenerator.class,
        Sha256TokenHasher.class,
        RateLimitAndConcurrencyWebFluxTest.ResilienceTestConfig.class
})
@TestPropertySource(properties = {
        "mongock.enabled=false",
        "pulsecheck.cors.allowed-origins=http://localhost:4200",
        "pulsecheck.security.jwt.secret=test_secret_key_with_at_least_32_characters_for_hs256!",
        "pulsecheck.security.jwt.issuer=pulsecheck-api",
        "pulsecheck.security.jwt.access-expiration-seconds=900",
        "pulsecheck.security.jwt.refresh-expiration-seconds=604800",
        "pulsecheck.sse.heartbeat-seconds=30",
        "pulsecheck.sse.max-subscribers=100",
        "pulsecheck.sse.ticket-expiration-seconds=30",
        "pulsecheck.rate-limit.enabled=true",
        "pulsecheck.rate-limit.window-seconds=60",
        "pulsecheck.rate-limit.auth-max-requests=2",
        "pulsecheck.rate-limit.stream-ticket-max-requests=2",
        "pulsecheck.rate-limit.api-max-requests=10",
        "pulsecheck.concurrency.enabled=true",
        "pulsecheck.concurrency.max-in-flight-requests=1"
})
class RateLimitAndConcurrencyWebFluxTest {

    @TestConfiguration
    @EnableConfigurationProperties({
            CorsProperties.class,
            JwtProperties.class,
            SseProperties.class,
            RateLimitProperties.class,
            ConcurrencyProperties.class
    })
    static class ResilienceTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private TokenProvider tokenProvider;

    @MockitoBean
    private MonitorStreamService monitorStreamService;

    @MockitoBean
    private MonitorService monitorService;

    @MockitoBean
    private MonitorHistoryService monitorHistoryService;

    private String validJwt;

    @BeforeEach
    void setUp() {
        AuthenticatedUser user = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));
        validJwt = tokenProvider.issueAccessToken(user).token();
    }

    @Test
    void shouldAttachRateLimitHeadersAndReturn429WithRetryAfterWhenQuotaExceeded() {
        webTestClient.post()
                .uri("/api/monitors/stream-ticket")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(RateLimitWebFilter.HEADER_RATE_LIMIT_LIMIT, "2")
                .expectHeader().valueEquals(RateLimitWebFilter.HEADER_RATE_LIMIT_REMAINING, "1");

        webTestClient.post()
                .uri("/api/monitors/stream-ticket")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(RateLimitWebFilter.HEADER_RATE_LIMIT_LIMIT, "2")
                .expectHeader().valueEquals(RateLimitWebFilter.HEADER_RATE_LIMIT_REMAINING, "0");

        webTestClient.post()
                .uri("/api/monitors/stream-ticket")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS)
                .expectHeader().exists(HttpHeaders.RETRY_AFTER)
                .expectHeader().valueEquals(RateLimitWebFilter.HEADER_RATE_LIMIT_REMAINING, "0")
                .expectBody()
                .jsonPath("$.status").isEqualTo(429)
                .jsonPath("$.title").isEqualTo("Demasiadas peticiones")
                .jsonPath("$.instance").isEqualTo("/api/monitors/stream-ticket");
    }

    @Test
    void shouldExcludeHealthEndpointFromRateLimiting() {
        for (int i = 0; i < 5; i++) {
            webTestClient.get()
                    .uri("/api/health")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().doesNotExist(RateLimitWebFilter.HEADER_RATE_LIMIT_LIMIT);
        }
    }

    @Test
    void shouldRejectExcessConcurrentRequestsWith503BulkheadAndReleaseSlotAfterCompletion() throws Exception {
        Sinks.One<MonitorResponse> heldResponse = Sinks.one();
        CountDownLatch subscribedLatch = new CountDownLatch(1);

        when(monitorService.findAll())
                .thenReturn(heldResponse.asMono().flux().doOnSubscribe(sub -> subscribedLatch.countDown()))
                .thenReturn(Flux.empty());

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> firstCall = executor.submit(() -> webTestClient.get()
                    .uri("/api/monitors")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                    .exchange()
                    .expectStatus().isOk());

            assertThat(subscribedLatch.await(5, TimeUnit.SECONDS)).isTrue();

            webTestClient.get()
                    .uri("/api/monitors")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                    .expectHeader().valueEquals(HttpHeaders.RETRY_AFTER, "1")
                    .expectBody()
                    .jsonPath("$.status").isEqualTo(503)
                    .jsonPath("$.title").isEqualTo("Capacidad temporalmente agotada")
                    .jsonPath("$.instance").isEqualTo("/api/monitors");

            heldResponse.tryEmitEmpty();
            firstCall.get(5, TimeUnit.SECONDS);

            StepVerifier.create(Flux.just("ok")).expectNext("ok").verifyComplete();

            webTestClient.get()
                    .uri("/api/monitors")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                    .exchange()
                    .expectStatus().isOk();
        } finally {
            executor.shutdownNow();
        }
    }
}
