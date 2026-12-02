package com.pulsecheck.security;

import com.pulsecheck.config.JwtProperties;
import com.pulsecheck.entity.Role;
import com.pulsecheck.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * HMAC-SHA256 implementation of {@link TokenProvider} backed by JJWT and a deterministic {@link Clock}.
 */
@Component
public class JwtTokenProvider implements TokenProvider {

    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_ROLES = "roles";

    private final JwtProperties jwtProperties;
    private final Clock clock;
    private final SecretKey signingKey;

    public JwtTokenProvider(JwtProperties jwtProperties, Clock clock) {
        this.jwtProperties = Objects.requireNonNull(jwtProperties, "jwtProperties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        byte[] keyBytes = jwtProperties.secret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes (256 bits) for HS256");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    @Override
    public IssuedAccessToken issueAccessToken(AuthenticatedUser user) {
        Objects.requireNonNull(user, "user must not be null");

        String jti = UUID.randomUUID().toString();
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plusSeconds(jwtProperties.accessExpirationSeconds());
        List<String> roleNames = user.roles().stream()
                .map(Role::name)
                .sorted()
                .toList();

        String compactToken = Jwts.builder()
                .id(jti)
                .issuer(jwtProperties.issuer())
                .subject(user.userId())
                .claim(CLAIM_EMAIL, user.email())
                .claim(CLAIM_ROLES, roleNames)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        return new IssuedAccessToken(
                compactToken,
                jti,
                expiresAt,
                jwtProperties.accessExpirationSeconds()
        );
    }

    @Override
    public AccessTokenClaims parseAndValidate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidTokenException("El access token no puede estar vacío");
        }

        try {
            Claims claims = Jwts.parser()
                    .clock(() -> Date.from(clock.instant()))
                    .verifyWith(signingKey)
                    .requireIssuer(jwtProperties.issuer())
                    .build()
                    .parseSignedClaims(rawToken)
                    .getPayload();

            String jti = requireNonBlank(claims.getId(), "jti");
            String userId = requireNonBlank(claims.getSubject(), "sub");
            String email = requireNonBlank(claims.get(CLAIM_EMAIL, String.class), CLAIM_EMAIL);
            Set<Role> roles = extractRoles(claims.get(CLAIM_ROLES));
            Instant issuedAt = requireDate(claims.getIssuedAt(), "iat");
            Instant expiresAt = requireDate(claims.getExpiration(), "exp");

            return new AccessTokenClaims(jti, userId, email, roles, issuedAt, expiresAt);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("Access token inválido o expirado", ex);
        }
    }

    private String requireNonBlank(String value, String claimName) {
        if (value == null || value.isBlank()) {
            throw new InvalidTokenException("Falta el claim requerido: " + claimName);
        }
        return value;
    }

    private Instant requireDate(Date date, String claimName) {
        if (date == null) {
            throw new InvalidTokenException("Falta el claim temporal requerido: " + claimName);
        }
        return date.toInstant();
    }

    private Set<Role> extractRoles(Object rawRoles) {
        if (!(rawRoles instanceof Collection<?> collection) || collection.isEmpty()) {
            throw new InvalidTokenException("El access token no contiene roles válidos");
        }
        return collection.stream()
                .map(Object::toString)
                .map(Role::valueOf)
                .collect(Collectors.toUnmodifiableSet());
    }
}
