package com.pulsecheck.config;

import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class MongoPoolConfig {

    @Bean
    public MongoClientSettingsBuilderCustomizer mongoPoolCustomizer(MongoPoolProperties properties) {
        return builder -> builder
                .applyToConnectionPoolSettings(pool -> pool
                        .maxSize(properties.maxSize())
                        .minSize(properties.minSize())
                        .maxWaitTime(properties.maxWaitTimeMs(), TimeUnit.MILLISECONDS)
                        .maxConnectionIdleTime(properties.maxConnectionIdleTimeMs(), TimeUnit.MILLISECONDS))
                .applyToSocketSettings(socket -> socket
                        .connectTimeout(properties.connectTimeoutMs(), TimeUnit.MILLISECONDS)
                        .readTimeout(properties.readTimeoutMs(), TimeUnit.MILLISECONDS));
    }
}
