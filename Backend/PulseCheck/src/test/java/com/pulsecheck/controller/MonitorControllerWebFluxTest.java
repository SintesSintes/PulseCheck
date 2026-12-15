package com.pulsecheck.controller;

import com.pulsecheck.config.CorsConfig;
import com.pulsecheck.config.CorsProperties;
import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.config.SseProperties;
import com.pulsecheck.config.TimeConfig;
import com.pulsecheck.dto.request.CreateMonitorRequest;
import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.entity.MonitorStatus;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.DuplicateResourceException;
import com.pulsecheck.exception.GlobalExceptionHandler;
import com.pulsecheck.exception.ResourceNotFoundException;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.security.BearerTokenServerAuthenticationConverter;
import com.pulsecheck.security.JwtReactiveAuthenticationManager;
import com.pulsecheck.security.JwtTokenProvider;
import com.pulsecheck.security.ProblemDetailAccessDeniedHandler;
import com.pulsecheck.security.ProblemDetailAuthenticationEntryPoint;
import com.pulsecheck.security.SecurityConfig;
import com.pulsecheck.security.SseTicketReactiveAuthenticationManager;
import com.pulsecheck.security.SseTicketServerAuthenticationConverter;
import com.pulsecheck.security.TokenProvider;
import com.pulsecheck.security.store.InMemorySseTicketStore;
import com.pulsecheck.security.store.InMemoryTokenBlacklistStore;
import com.pulsecheck.service.MonitorHistoryService;
import com.pulsecheck.service.MonitorService;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@WebFluxTest(controllers = MonitorController.class)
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
        SecureRandomTokenGenerator.class,
        Sha256TokenHasher.class,
        MonitorControllerWebFluxTest.JacksonTestConfig.class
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
class MonitorControllerWebFluxTest {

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
    void shouldRejectUnauthenticatedCreateWith401() {
        CreateMonitorRequest request = new CreateMonitorRequest("API", "https://api.example.com", 30, 3000, 200);

        webTestClient.post()
                .uri("/api/monitors")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void shouldCreateMonitorReturn201WithLocationHeader() {
        Instant now = Instant.parse("2026-12-06T12:00:00Z");
        CreateMonitorRequest request = new CreateMonitorRequest("API Pagos", "https://api.pagos.com", 30, 3000, 200);
        MonitorResponse response = new MonitorResponse(
                "mon-1",
                "API Pagos",
                "https://api.pagos.com",
                30,
                3000,
                200,
                true,
                MonitorStatus.PENDING,
                null,
                null,
                now,
                now
        );
        when(monitorService.create(any(CreateMonitorRequest.class))).thenReturn(Mono.just(response));

        webTestClient.post()
                .uri("/api/monitors")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals(HttpHeaders.LOCATION, "/api/monitors/mon-1")
                .expectBody()
                .jsonPath("$.id").isEqualTo("mon-1")
                .jsonPath("$.lastStatus").isEqualTo("PENDING");
    }

    @Test
    void shouldDefaultExpectedStatusCodeTo200WhenOmittedOnCreate() {
        Instant now = Instant.parse("2026-12-06T12:00:00Z");
        MonitorResponse response = new MonitorResponse(
                "mon-2",
                "API Default",
                "https://api.default.com",
                30,
                3000,
                200,
                true,
                MonitorStatus.PENDING,
                null,
                null,
                now,
                now
        );
        when(monitorService.create(org.mockito.ArgumentMatchers.argThat(req -> req.expectedStatusCode().equals(200))))
                .thenReturn(Mono.just(response));

        String payloadWithoutExpectedStatus = """
                {
                  "name": "API Default",
                  "url": "https://api.default.com",
                  "intervalSeconds": 30,
                  "timeoutMs": 3000
                }
                """;

        webTestClient.post()
                .uri("/api/monitors")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payloadWithoutExpectedStatus)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.expectedStatusCode").isEqualTo(200);
    }

    @Test
    void shouldRejectOutOfRangeExpectedStatusCodeWith400() {
        CreateMonitorRequest invalidStatus = new CreateMonitorRequest("API", "https://api.example.com", 30, 3000, 99);

        webTestClient.post()
                .uri("/api/monitors")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(invalidStatus)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.errors.expectedStatusCode").isEqualTo("El código HTTP esperado debe estar entre 100 y 599");
    }

    @Test
    void shouldRejectTimeoutGreaterOrEqualThanIntervalWith400FieldError() {
        CreateMonitorRequest invalidTimings = new CreateMonitorRequest("API", "https://api.example.com", 10, 15000, 200);

        webTestClient.post()
                .uri("/api/monitors")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(invalidTimings)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.instance").isEqualTo("/api/monitors")
                .jsonPath("$.errors.timeoutMs").isEqualTo("El timeout en milisegundos debe ser menor al intervalo de chequeo");
    }

    @Test
    void shouldReturn409ConflictOnDuplicateUrl() {
        CreateMonitorRequest request = new CreateMonitorRequest("API", "https://dup.example.com", 30, 3000, 200);
        when(monitorService.create(any(CreateMonitorRequest.class)))
                .thenReturn(Mono.error(new DuplicateResourceException("Ya existe un monitor registrado para la URL: https://dup.example.com")));

        webTestClient.post()
                .uri("/api/monitors")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.instance").isEqualTo("/api/monitors");
    }

    @Test
    void shouldReturn400WhenPathVariableIdHasInvalidFormat() {
        webTestClient.get()
                .uri("/api/monitors/bad$id!")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.errors.id").isEqualTo("El identificador del monitor tiene un formato inválido");
    }

    @Test
    void shouldReturn404WhenMonitorDoesNotExist() {
        when(monitorService.findById("mon-404"))
                .thenReturn(Mono.error(new ResourceNotFoundException("No se encontró el monitor con id: mon-404")));

        webTestClient.get()
                .uri("/api/monitors/mon-404")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.instance").isEqualTo("/api/monitors/mon-404");
    }

    @Test
    void shouldDeleteMonitorAndReturn204NoContent() {
        when(monitorService.delete("mon-1")).thenReturn(Mono.empty());

        webTestClient.delete()
                .uri("/api/monitors/mon-1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void shouldReturnHistorySummaryWith200Ok() {
        HistorySummaryResponse summary = new HistorySummaryResponse("mon-1", 99.5, 45L, 20, List.of());
        when(monitorHistoryService.getHistory("mon-1", 50)).thenReturn(Mono.just(summary));

        webTestClient.get()
                .uri("/api/monitors/mon-1/history?limit=50")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.monitorId").isEqualTo("mon-1")
                .jsonPath("$.uptimePercentage").isEqualTo(99.5)
                .jsonPath("$.averageLatencyMs").isEqualTo(45);
    }
}
