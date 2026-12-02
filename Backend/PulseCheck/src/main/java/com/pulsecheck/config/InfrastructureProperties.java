package com.pulsecheck.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pulsecheck.infrastructure")
public record InfrastructureProperties(
                @NotBlank @Pattern(regexp = "(?i)none|redis", message = "pulsecheck.infrastructure.token-store must be 'None' or 'Redis'") String tokenStore,

                @NotBlank @Pattern(regexp = "(?i)none|smtp", message = "pulsecheck.infrastructure.email-provider must be 'None' or 'Smtp'") String emailProvider) {
}
