package com.pulsecheck.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableReactiveMethodSecurity;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.authentication.ServerAuthenticationEntryPointFailureHandler;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy;
import org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter.Mode;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;

import java.time.Duration;

@Configuration
@EnableWebFluxSecurity
@EnableReactiveMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_AUTH_ENDPOINTS = {
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/refresh",
            "/api/auth/forgot-password",
            "/api/auth/reset-password"
    };

    private static final String[] PUBLIC_HEALTH_ENDPOINTS = {
            "/api/health",
            "/actuator/health",
            "/actuator/info"
    };

    private static final String SSE_STREAM_ENDPOINT = "/api/monitors/stream";

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            JwtReactiveAuthenticationManager jwtAuthenticationManager,
            BearerTokenServerAuthenticationConverter bearerConverter,
            SseTicketReactiveAuthenticationManager sseTicketAuthenticationManager,
            SseTicketServerAuthenticationConverter sseTicketConverter,
            ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
            ProblemDetailAccessDeniedHandler accessDeniedHandler) {

        ServerAuthenticationEntryPointFailureHandler failureHandler =
                new ServerAuthenticationEntryPointFailureHandler(authenticationEntryPoint);

        AuthenticationWebFilter sseTicketAuthWebFilter = new AuthenticationWebFilter(sseTicketAuthenticationManager);
        sseTicketAuthWebFilter.setServerAuthenticationConverter(sseTicketConverter);
        sseTicketAuthWebFilter.setRequiresAuthenticationMatcher(
                ServerWebExchangeMatchers.pathMatchers(HttpMethod.GET, SSE_STREAM_ENDPOINT)
        );
        sseTicketAuthWebFilter.setSecurityContextRepository(NoOpServerSecurityContextRepository.getInstance());
        sseTicketAuthWebFilter.setAuthenticationFailureHandler(failureHandler);

        AuthenticationWebFilter jwtAuthWebFilter = new AuthenticationWebFilter(jwtAuthenticationManager);
        jwtAuthWebFilter.setServerAuthenticationConverter(bearerConverter);
        jwtAuthWebFilter.setSecurityContextRepository(NoOpServerSecurityContextRepository.getInstance());
        jwtAuthWebFilter.setAuthenticationFailureHandler(failureHandler);

        return http
                .cors(Customizer.withDefaults())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .headers(headers -> headers
                        .hsts(hsts -> hsts.includeSubdomains(true).maxAge(Duration.ofDays(365)))
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.mode(Mode.DENY))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .permissionsPolicy(permissions -> permissions.policy("geolocation=(), microphone=(), camera=()")))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers(HttpMethod.POST, PUBLIC_AUTH_ENDPOINTS).permitAll()
                        .pathMatchers(HttpMethod.GET, PUBLIC_HEALTH_ENDPOINTS).permitAll()
                        .anyExchange().authenticated())
                .addFilterBefore(sseTicketAuthWebFilter, SecurityWebFiltersOrder.AUTHENTICATION)
                .addFilterAt(jwtAuthWebFilter, SecurityWebFiltersOrder.AUTHENTICATION)
                .build();
    }
}
