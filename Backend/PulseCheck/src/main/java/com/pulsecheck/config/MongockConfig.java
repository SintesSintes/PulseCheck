package com.pulsecheck.config;

import com.mongodb.reactivestreams.client.MongoClient;
import io.mongock.driver.api.driver.ConnectionDriver;
import io.mongock.driver.mongodb.reactive.driver.MongoReactiveDriver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures Mongock's reactive MongoDB connection driver.
 */
@Configuration
public class MongockConfig {

    @Bean
    public ConnectionDriver connectionDriver(
            MongoClient reactiveMongoClient,
            @Value("${spring.data.mongodb.database:pulsecheck_db}") String databaseName) {
        return MongoReactiveDriver.withDefaultLock(reactiveMongoClient, databaseName);
    }
}
