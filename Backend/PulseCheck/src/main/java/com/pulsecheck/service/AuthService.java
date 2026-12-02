package com.pulsecheck.service;

import com.pulsecheck.dto.request.LoginRequest;
import com.pulsecheck.dto.request.RegisterRequest;
import reactor.core.publisher.Mono;

/**
 * Inbound port managing user registration, authentication, token rotation, and logout revocation.
 */
public interface AuthService {

    Mono<AuthTokensBundle> register(RegisterRequest request);

    Mono<AuthTokensBundle> login(LoginRequest request);

    Mono<AuthTokensBundle> refresh(String rawRefreshToken);

    Mono<Void> logout(String rawAccessToken, String rawRefreshToken);
}
