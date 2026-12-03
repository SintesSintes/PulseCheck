package com.pulsecheck.controller;

import com.pulsecheck.dto.request.ForgotPasswordRequest;
import com.pulsecheck.dto.request.LoginRequest;
import com.pulsecheck.dto.request.RegisterRequest;
import com.pulsecheck.dto.request.ResetPasswordRequest;
import com.pulsecheck.dto.response.AuthResponse;
import com.pulsecheck.dto.response.MessageResponse;
import com.pulsecheck.service.AuthService;
import com.pulsecheck.service.AuthTokensBundle;
import com.pulsecheck.service.PasswordRecoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

        private final AuthService authService;
        private final PasswordRecoveryService passwordRecoveryService;
        private final RefreshTokenCookieManager cookieManager;

        @PostMapping("/register")
        public Mono<ResponseEntity<AuthResponse>> register(
                        @Valid @RequestBody RegisterRequest request,
                        ServerHttpResponse httpResponse) {
                return authService.register(request)
                                .map(bundle -> buildAuthResponseEntity(bundle, httpResponse, HttpStatus.CREATED));
        }

        @PostMapping("/login")
        public Mono<ResponseEntity<AuthResponse>> login(
                        @Valid @RequestBody LoginRequest request,
                        ServerHttpResponse httpResponse) {
                return authService.login(request)
                                .map(bundle -> buildAuthResponseEntity(bundle, httpResponse, HttpStatus.OK));
        }

        @PostMapping("/refresh")
        public Mono<ResponseEntity<AuthResponse>> refresh(
                        ServerHttpRequest httpRequest,
                        ServerHttpResponse httpResponse) {
                String rawRefreshToken = cookieManager.extractRefreshToken(httpRequest);
                return authService.refresh(rawRefreshToken)
                                .map(bundle -> buildAuthResponseEntity(bundle, httpResponse, HttpStatus.OK));
        }

        @PostMapping("/logout")
        public Mono<ResponseEntity<Void>> logout(
                        Authentication authentication,
                        ServerHttpRequest httpRequest,
                        ServerHttpResponse httpResponse) {
                String rawAccessToken = (String) authentication.getCredentials();
                String rawRefreshToken = cookieManager.extractRefreshToken(httpRequest);

                return authService.logout(rawAccessToken, rawRefreshToken)
                                .then(Mono.fromCallable(() -> {
                                        httpResponse.addCookie(cookieManager.clearRefreshCookie());
                                        return ResponseEntity.noContent().build();
                                }));
        }

        @PostMapping("/forgot-password")
        public Mono<ResponseEntity<MessageResponse>> forgotPassword(
                        @Valid @RequestBody ForgotPasswordRequest request) {
                return passwordRecoveryService.requestPasswordReset(request)
                                .map(ResponseEntity::ok);
        }

        @PostMapping("/reset-password")
        public Mono<ResponseEntity<MessageResponse>> resetPassword(
                        @Valid @RequestBody ResetPasswordRequest request) {
                return passwordRecoveryService.resetPassword(request)
                                .map(ResponseEntity::ok);
        }

        private ResponseEntity<AuthResponse> buildAuthResponseEntity(
                        AuthTokensBundle bundle,
                        ServerHttpResponse httpResponse,
                        HttpStatus status) {
                httpResponse.addCookie(cookieManager.createRefreshCookie(bundle.rawRefreshToken()));
                return ResponseEntity.status(status)
                                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                                .body(bundle.response());
        }
}
