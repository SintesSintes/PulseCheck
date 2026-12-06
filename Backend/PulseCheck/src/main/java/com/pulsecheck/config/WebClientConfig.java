package com.pulsecheck.config;

import io.netty.channel.ChannelOption;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient healthCheckWebClient(EngineProperties engineProperties, HttpPoolProperties httpPoolProperties) {
        ConnectionProvider connectionProvider = ConnectionProvider.builder("pulsecheck-http-pool")
                .maxConnections(httpPoolProperties.maxConnections())
                .pendingAcquireTimeout(Duration.ofMillis(httpPoolProperties.pendingAcquireTimeoutMs()))
                .maxIdleTime(Duration.ofMillis(httpPoolProperties.maxIdleTimeMs()))
                .maxLifeTime(Duration.ofMillis(httpPoolProperties.maxLifeTimeMs()))
                .evictInBackground(Duration.ofMillis(httpPoolProperties.evictInBackgroundMs()))
                .build();

        int connectTimeoutMs = (int) Math.min(engineProperties.defaultTimeoutMs(), Integer.MAX_VALUE);

        HttpClient httpClient = HttpClient.create(connectionProvider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectTimeoutMs)
                .followRedirect(false)
                .compress(true);

        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }
}
