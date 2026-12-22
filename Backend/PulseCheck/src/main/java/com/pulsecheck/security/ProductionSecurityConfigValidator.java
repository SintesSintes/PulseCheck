package com.pulsecheck.security;

import com.pulsecheck.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Fail-fast guard active on {@code prod} profile to prevent starting with insecure
 * development JWT secrets (OWASP A02 / A04).
 */
@Slf4j
@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProductionSecurityConfigValidator implements InitializingBean {

    static final String DEFAULT_DEV_JWT_SECRET =
            "pulsecheck_dev_secret_key_must_be_at_least_32_bytes_long_2026!";

    private final JwtProperties jwtProperties;

    @Override
    public void afterPropertiesSet() {
        String secret = jwtProperties.secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("[SECURITY] JWT_SECRET debe estar configurado en el perfil prod");
        }
        if (DEFAULT_DEV_JWT_SECRET.equals(secret)) {
            throw new IllegalStateException(
                    "[SECURITY] No se permite iniciar en perfil prod con el JWT_SECRET por defecto de desarrollo"
            );
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "[SECURITY] JWT_SECRET debe tener al menos 32 bytes (256 bits) en el perfil prod"
            );
        }
        log.info("[SECURITY] Validación de configuración JWT de producción aprobada");
    }
}
