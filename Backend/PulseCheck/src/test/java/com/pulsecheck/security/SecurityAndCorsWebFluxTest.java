package com.pulsecheck.security;

import com.pulsecheck.config.CorsConfig;
import com.pulsecheck.config.CorsProperties;
import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.config.SseProperties;
import com.pulsecheck.config.TimeConfig;
import com.pulsecheck.controller.HealthController;
import com.pulsecheck.controller.MonitorStreamController;
import com.pulsecheck.dto.response.MonitorCheckEvent;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.GlobalExceptionHandler;
import com.pulsecheck.security.store.InMemorySseTicketStore;
import com.pulsecheck.security.store.InMemoryTokenBlacklistStore;
import com.pulsecheck.security.store.SseTicketStore;
import com.pulsecheck.service.MonitorStreamService;
import com.pulsecheck.service.SseTicketService;
import com.pulsecheck.service.impl.SseTicketServiceImpl;
import com.pulsecheck.util.SecureRandomTokenGenerator;
import com.pulsecheck.util.Sha256TokenHasher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Set;

import static org.mockito.Mockito.when;

@WebFluxTest(controllers = {HealthController.class, MonitorStreamController.class})
@Import({
        SecurityConfig.class,
        CorsConfig.class,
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
        SseTicketServiceImpl.class,
        SecureRandomTokenGenerator.class,
        Sha256TokenHasher.class,
        SecurityAndCorsWebFluxTest.JacksonTestConfig.class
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
        "pulsecheck.sse.ticket-expiration-seconds=30"
})
class SecurityAndCorsWebFluxTest {

    @TestConfiguration
    @EnableConfigurationProperties({CorsProperties.class, JwtProperties.class, SseProperties.class})
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private SseTicketStore sseTicketStore;

    @MockitoBean
    private MonitorStreamService monitorStreamService;

    @Test
    void shouldAllowPublicHealthEndpointAndAttachOwaspSecurityHeaders() {
        webTestClient.get()
                .uri("/api/health")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Content-Type-Options", "nosniff")
                .expectHeader().valueEquals("X-Frame-Options", "DENY")
                .expectHeader().valueEquals("Referrer-Policy", "no-referrer")
                .expectHeader().exists("Content-Security-Policy")
                .expectHeader().exists("Permissions-Policy")
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void shouldRespond200ToCorsPreflightOptionsFromAngularOrigin() {
        webTestClient.options()
                .uri("http://localhost:8080/api/monitors/stream")
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Cache-Control,Last-Event-ID")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200")
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
    }

    @Test
    void shouldRejectUnauthenticatedStreamRequestsWith401() {
        webTestClient.get()
                .uri("/api/monitors/stream")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void shouldIssueTicketWithJwtAuthenticateStreamOnceAndRejectReuse() {
        AuthenticatedUser user = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));
        String jwt = tokenProvider.issueAccessToken(user).token();

        MonitorCheckEvent sampleEvent = new MonitorCheckEvent(
                "mon-1",
                MonitorStatus.UP,
                200,
                35L,
                Instant.parse("2026-12-06T03:00:00Z")
        );
        when(monitorStreamService.subscribe()).thenReturn(Flux.just(
                ServerSentEvent.<MonitorCheckEvent>builder()
                        .event("monitor-check")
                        .data(sampleEvent)
                        .build()
        ));

        String ticket = webTestClient.post()
                .uri("/api/monitors/stream-ticket")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.CACHE_CONTROL, "no-store")
                .expectBody(com.pulsecheck.dto.response.StreamTicketResponse.class)
                .returnResult()
                .getResponseBody()
                .ticket();

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/monitors/stream").queryParam("ticket", ticket).build())
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)
                .expectHeader().valueEquals("X-Accel-Buffering", "no");

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/monitors/stream").queryParam("ticket", ticket).build())
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void shouldNotAllowSseTicketOnNonStreamEndpoint() {
        AuthenticatedUser user = new AuthenticatedUser("u-1", "pablo@pulsecheck.io", Set.of(Role.ROLE_USER));
        String ticket = sseTicketStore.createTicket(user).block();

        webTestClient.post()
                .uri(uriBuilder -> uriBuilder.path("/api/monitors/stream-ticket").queryParam("ticket", ticket).build())
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
