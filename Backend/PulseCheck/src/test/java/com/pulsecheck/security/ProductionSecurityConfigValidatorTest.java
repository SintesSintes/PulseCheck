package com.pulsecheck.security;

import com.pulsecheck.config.JwtProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecurityConfigValidatorTest {

    @Test
    void shouldRejectDefaultDevJwtSecretInProdProfile() {
        JwtProperties properties = new JwtProperties(
                ProductionSecurityConfigValidator.DEFAULT_DEV_JWT_SECRET,
                "pulsecheck-api",
                900L,
                604800L
        );
        ProductionSecurityConfigValidator validator = new ProductionSecurityConfigValidator(properties);

        assertThatThrownBy(validator::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("desarrollo");
    }

    @Test
    void shouldRejectShortJwtSecretInProdProfile() {
        JwtProperties properties = new JwtProperties("too-short-secret", "pulsecheck-api", 900L, 604800L);
        ProductionSecurityConfigValidator validator = new ProductionSecurityConfigValidator(properties);

        assertThatThrownBy(validator::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void shouldAcceptStrongCustomJwtSecretInProdProfile() {
        JwtProperties properties = new JwtProperties(
                "prod_unique_secret_key_with_high_entropy_value_2026!",
                "pulsecheck-api",
                900L,
                604800L
        );
        ProductionSecurityConfigValidator validator = new ProductionSecurityConfigValidator(properties);

        assertThatCode(validator::afterPropertiesSet).doesNotThrowAnyException();
    }
}
