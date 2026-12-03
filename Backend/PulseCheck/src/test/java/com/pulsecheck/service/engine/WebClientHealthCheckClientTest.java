package com.pulsecheck.service.engine;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.entity.MonitorStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.net.ConnectException;
import java.net.InetAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class WebClientHealthCheckClientTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T03:00:00Z");

    @Test
    void shouldClassifyUpWhenStatusMatchesExpected() {
        WebClient client = mockWebClient(request -> Mono.just(ClientResponse.create(HttpStatus.OK).build()));
        WebClientHealthCheckClient healthCheckClient = buildClient(client, true);

        StepVerifier.create(healthCheckClient.executeCheck(sampleMonitor(200, 1000)))
                .assertNext(outcome -> {
                    assertThat(outcome.status()).isEqualTo(MonitorStatus.UP);
                    assertThat(outcome.httpStatusCode()).isEqualTo(200);
                    assertThat(outcome.errorMessage()).isNull();
                    assertThat(outcome.checkedAt()).isEqualTo(FIXED_NOW);
                })
                .verifyComplete();
    }

    @Test
    void shouldClassifyDownWhenStatusDiffersFromExpected() {
        WebClient client = mockWebClient(request -> Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build()));
        WebClientHealthCheckClient healthCheckClient = buildClient(client, true);

        StepVerifier.create(healthCheckClient.executeCheck(sampleMonitor(200, 1000)))
                .assertNext(outcome -> {
                    assertThat(outcome.status()).isEqualTo(MonitorStatus.DOWN);
                    assertThat(outcome.httpStatusCode()).isEqualTo(503);
                    assertThat(outcome.errorMessage()).contains("503");
                })
                .verifyComplete();
    }

    @Test
    void shouldClassifyTimeoutUsingVirtualTime() {
        WebClient client = mockWebClient(request -> Mono.never());
        WebClientHealthCheckClient healthCheckClient = buildClient(client, true);

        StepVerifier.withVirtualTime(() -> healthCheckClient.executeCheck(sampleMonitor(200, 1500)))
                .thenAwait(Duration.ofMillis(1501))
                .assertNext(outcome -> {
                    assertThat(outcome.status()).isEqualTo(MonitorStatus.TIMEOUT);
                    assertThat(outcome.httpStatusCode()).isNull();
                    assertThat(outcome.errorMessage()).isEqualTo("Tiempo de espera agotado");
                })
                .verifyComplete();
    }

    @Test
    void shouldClassifyDownWhenNetworkFails() {
        WebClient client = mockWebClient(request -> Mono.error(new WebClientRequestException(
                new ConnectException("Connection refused"),
                HttpMethod.GET,
                URI.create("https://api.example.com"),
                HttpHeaders.EMPTY
        )));
        WebClientHealthCheckClient healthCheckClient = buildClient(client, true);

        StepVerifier.create(healthCheckClient.executeCheck(sampleMonitor(200, 1000)))
                .assertNext(outcome -> {
                    assertThat(outcome.status()).isEqualTo(MonitorStatus.DOWN);
                    assertThat(outcome.httpStatusCode()).isNull();
                    assertThat(outcome.errorMessage()).contains("Connection refused");
                })
                .verifyComplete();
    }

    @Test
    void shouldBlockSsrfTargetBeforeSendingHttpRequest() {
        WebClient client = mockWebClient(request -> {
            throw new AssertionError("No debe ejecutarse la llamada HTTP si SSRF bloquea");
        });
        WebClientHealthCheckClient healthCheckClient = buildClient(client, false);

        StepVerifier.create(healthCheckClient.executeCheck(sampleMonitor(200, 1000)))
                .assertNext(outcome -> {
                    assertThat(outcome.status()).isEqualTo(MonitorStatus.DOWN);
                    assertThat(outcome.errorMessage()).contains("SSRF");
                })
                .verifyComplete();
    }

    private WebClient mockWebClient(ExchangeFunction exchangeFunction) {
        return WebClient.builder().exchangeFunction(exchangeFunction).build();
    }

    private WebClientHealthCheckClient buildClient(WebClient webClient, boolean allowPrivateNetworks) {
        EngineProperties props = new EngineProperties(true, allowPrivateNetworks, 5000L, 20, 5000L);
        SsrfProtectionGuard guard = new SsrfProtectionGuard(
                props,
                host -> new InetAddress[]{InetAddress.getByAddress(host, new byte[]{127, 0, 0, 1})}
        );
        return new WebClientHealthCheckClient(webClient, guard, props, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
    }

    private Monitor sampleMonitor(int expectedStatus, int timeoutMs) {
        return Monitor.builder()
                .id("mon-1")
                .name("Test")
                .url("https://api.example.com/health")
                .intervalSeconds(30)
                .timeoutMs(timeoutMs)
                .expectedStatusCode(expectedStatus)
                .active(true)
                .build();
    }
}
