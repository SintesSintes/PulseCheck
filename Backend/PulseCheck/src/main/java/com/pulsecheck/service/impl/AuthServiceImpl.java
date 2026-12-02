package com.pulsecheck.service.impl;

import com.pulsecheck.dto.request.LoginRequest;
import com.pulsecheck.dto.request.RegisterRequest;
import com.pulsecheck.dto.response.AuthResponse;
import com.pulsecheck.entity.User;
import com.pulsecheck.exception.EmailAlreadyRegisteredException;
import com.pulsecheck.exception.InvalidCredentialsException;
import com.pulsecheck.exception.InvalidTokenException;
import com.pulsecheck.mapper.UserMapper;
import com.pulsecheck.repository.UserRepository;
import com.pulsecheck.security.AccessTokenClaims;
import com.pulsecheck.security.AuthenticatedUser;
import com.pulsecheck.security.IssuedAccessToken;
import com.pulsecheck.security.ReactivePasswordHasher;
import com.pulsecheck.security.TokenProvider;
import com.pulsecheck.security.store.RefreshTokenStore;
import com.pulsecheck.security.store.TokenBlacklistStore;
import com.pulsecheck.service.AuthService;
import com.pulsecheck.service.AuthTokensBundle;
import com.pulsecheck.util.EmailNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Clock;

/**
 * Reactive implementation of {@link AuthService}.
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final ReactivePasswordHasher passwordHasher;
    private final TokenProvider tokenProvider;
    private final RefreshTokenStore refreshTokenStore;
    private final TokenBlacklistStore tokenBlacklistStore;
    private final UserMapper userMapper;
    private final Clock clock;

    @Override
    public Mono<AuthTokensBundle> register(RegisterRequest request) {
        String normalizedEmail = EmailNormalizer.normalize(request.email());

        return userRepository.existsByEmail(normalizedEmail)
                .flatMap(exists -> {
                    if (Boolean.TRUE.equals(exists)) {
                        return Mono.error(new EmailAlreadyRegisteredException(normalizedEmail));
                    }
                    return passwordHasher.hash(request.password())
                            .map(passwordHash -> User.createNew(
                                    normalizedEmail,
                                    passwordHash,
                                    request.fullName(),
                                    clock.instant()
                            ))
                            .flatMap(userRepository::save)
                            .onErrorMap(
                                    DuplicateKeyException.class,
                                    ex -> new EmailAlreadyRegisteredException(normalizedEmail)
                            )
                            .flatMap(this::issueTokensForUser);
                });
    }

    @Override
    public Mono<AuthTokensBundle> login(LoginRequest request) {
        String normalizedEmail = EmailNormalizer.normalize(request.email());

        return userRepository.findByEmail(normalizedEmail)
                .filter(User::isEnabled)
                .switchIfEmpty(Mono.error(new InvalidCredentialsException()))
                .flatMap(user -> passwordHasher.matches(request.password(), user.getPasswordHash())
                        .flatMap(matched -> Boolean.TRUE.equals(matched)
                                ? issueTokensForUser(user)
                                : Mono.error(new InvalidCredentialsException())));
    }

    @Override
    public Mono<AuthTokensBundle> refresh(String rawRefreshToken) {
        return refreshTokenStore.consumeSession(rawRefreshToken)
                .flatMap(session -> userRepository.findById(session.userId()))
                .filter(User::isEnabled)
                .switchIfEmpty(Mono.error(new InvalidTokenException("La cuenta asociada a la sesión ya no está activa")))
                .flatMap(this::issueTokensForUser);
    }

    @Override
    public Mono<Void> logout(String rawAccessToken, String rawRefreshToken) {
        Mono<Void> blacklistAccessMono = Mono.fromCallable(() -> tokenProvider.parseAndValidate(rawAccessToken))
                .flatMap((AccessTokenClaims claims) -> tokenBlacklistStore.blacklist(claims.jti(), claims.expiresAt()));

        Mono<Void> revokeRefreshMono = refreshTokenStore.revokeToken(rawRefreshToken);

        return Mono.when(blacklistAccessMono, revokeRefreshMono);
    }

    private Mono<AuthTokensBundle> issueTokensForUser(User user) {
        AuthenticatedUser principal = userMapper.toAuthenticatedUser(user);
        IssuedAccessToken accessToken = tokenProvider.issueAccessToken(principal);

        return refreshTokenStore.createSession(principal)
                .map(rawRefreshToken -> new AuthTokensBundle(
                        AuthResponse.bearer(
                                accessToken.token(),
                                accessToken.expiresInSeconds(),
                                userMapper.toResponse(user)
                        ),
                        rawRefreshToken
                ));
    }
}
