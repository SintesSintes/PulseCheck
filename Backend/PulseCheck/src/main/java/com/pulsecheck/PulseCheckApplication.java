package com.pulsecheck;

import io.mongock.runner.springboot.EnableMongock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@EnableMongock
@ConfigurationPropertiesScan
@SpringBootApplication
public class PulseCheckApplication {

    public static void main(String[] args) {
        SpringApplication.run(PulseCheckApplication.class, args);
    }
}
