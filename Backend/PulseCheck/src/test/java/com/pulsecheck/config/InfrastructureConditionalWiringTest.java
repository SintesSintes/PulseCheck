package com.pulsecheck.config;

import com.pulsecheck.mapper.CheckResultMapper;
import com.pulsecheck.security.store.InMemoryPasswordResetTokenStore;
import com.pulsecheck.security.store.InMemoryRateLimiterStore;
import com.pulsecheck.security.store.InMemoryRefreshTokenStore;
import com.pulsecheck.security.store.InMemorySseTicketStore;
import com.pulsecheck.security.store.InMemoryTokenBlacklistStore;
import com.pulsecheck.security.store.PasswordResetTokenStore;
import com.pulsecheck.security.store.RateLimiterStore;
import com.pulsecheck.security.store.RedisPasswordResetTokenStore;
import com.pulsecheck.security.store.RedisRateLimiterStore;
import com.pulsecheck.security.store.RedisRefreshTokenStore;
import com.pulsecheck.security.store.RedisSseTicketStore;
import com.pulsecheck.security.store.RedisTokenBlacklistStore;
import com.pulsecheck.security.store.RefreshTokenStore;
import com.pulsecheck.security.store.SseTicketStore;
import com.pulsecheck.security.store.TokenBlacklistStore;
import com.pulsecheck.service.cache.InMemoryMonitorCacheStore;
import com.pulsecheck.service.cache.MonitorCacheStore;
import com.pulsecheck.service.cache.RedisMonitorCacheStore;
import com.pulsecheck.service.event.CheckResultEventPublisher;
import com.pulsecheck.service.event.NoOpCheckResultEventPublisher;
import com.pulsecheck.service.impl.MonitorStreamServiceImpl;
import com.pulsecheck.service.notification.LoggingPasswordResetNotifier;
import com.pulsecheck.service.notification.PasswordResetNotifier;
import com.pulsecheck.service.notification.SmtpPasswordResetNotifier;
import com.pulsecheck.util.SecureRandomTokenGenerator;
import com.pulsecheck.util.Sha256TokenHasher;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class InfrastructureConditionalWiringTest {

    @Configuration
    @EnableConfigurationProperties({
            JwtProperties.class,
            PasswordResetProperties.class,
            InfrastructureProperties.class,
            SseProperties.class,
            CacheProperties.class
    })
    static class TestInfraDepsConfig {

        @Bean
        ReactiveStringRedisTemplate reactiveStringRedisTemplate() {
            return Mockito.mock(ReactiveStringRedisTemplate.class);
        }

        @Bean
        JavaMailSender javaMailSender() {
            return Mockito.mock(JavaMailSender.class);
        }

        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    TestInfraDepsConfig.class,
                    TimeConfig.class,
                    SecureRandomTokenGenerator.class,
                    Sha256TokenHasher.class,
                    CheckResultMapper.class,
                    InMemoryTokenBlacklistStore.class,
                    InMemoryRefreshTokenStore.class,
                    InMemoryPasswordResetTokenStore.class,
                    InMemorySseTicketStore.class,
                    InMemoryRateLimiterStore.class,
                    InMemoryMonitorCacheStore.class,
                    RedisTokenBlacklistStore.class,
                    RedisRefreshTokenStore.class,
                    RedisPasswordResetTokenStore.class,
                    RedisSseTicketStore.class,
                    RedisRateLimiterStore.class,
                    RedisMonitorCacheStore.class,
                    LoggingPasswordResetNotifier.class,
                    SmtpPasswordResetNotifier.class,
                    MonitorStreamServiceImpl.class,
                    NoOpCheckResultEventPublisher.class
            )
            .withPropertyValues(
                    "pulsecheck.security.jwt.secret=test_secret_key_with_at_least_32_characters_for_hs256!",
                    "pulsecheck.security.jwt.issuer=pulsecheck-api",
                    "pulsecheck.security.jwt.access-expiration-seconds=900",
                    "pulsecheck.security.jwt.refresh-expiration-seconds=604800",
                    "pulsecheck.security.password-reset.expiration-seconds=900",
                    "pulsecheck.security.password-reset.frontend-reset-url=http://localhost:4200/reset-password",
                    "pulsecheck.security.password-reset.mail-from=no-reply@pulsecheck.local",
                    "pulsecheck.sse.heartbeat-seconds=30",
                    "pulsecheck.sse.max-subscribers=100",
                    "pulsecheck.sse.ticket-expiration-seconds=30",
                    "pulsecheck.cache.enabled=true",
                    "pulsecheck.cache.monitors-ttl-seconds=60",
                    "pulsecheck.cache.history-ttl-seconds=30"
            );

    @Test
    void shouldWireInMemoryStoresAndLoggingNotifierWhenSetToNone() {
        contextRunner
                .withPropertyValues(
                        "pulsecheck.infrastructure.token-store=None",
                        "pulsecheck.infrastructure.email-provider=None"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(TokenBlacklistStore.class);
                    assertThat(context.getBean(TokenBlacklistStore.class)).isInstanceOf(InMemoryTokenBlacklistStore.class);
                    assertThat(context.getBean(RefreshTokenStore.class)).isInstanceOf(InMemoryRefreshTokenStore.class);
                    assertThat(context.getBean(PasswordResetTokenStore.class)).isInstanceOf(InMemoryPasswordResetTokenStore.class);
                    assertThat(context.getBean(SseTicketStore.class)).isInstanceOf(InMemorySseTicketStore.class);
                    assertThat(context.getBean(RateLimiterStore.class)).isInstanceOf(InMemoryRateLimiterStore.class);
                    assertThat(context.getBean(MonitorCacheStore.class)).isInstanceOf(InMemoryMonitorCacheStore.class);
                    assertThat(context.getBean(PasswordResetNotifier.class)).isInstanceOf(LoggingPasswordResetNotifier.class);
                    assertThat(context.getBean(CheckResultEventPublisher.class)).isInstanceOf(MonitorStreamServiceImpl.class);
                });
    }

    @Test
    void shouldWireRedisStoresAndSmtpNotifierWhenSetToRedisAndSmtp() {
        contextRunner
                .withPropertyValues(
                        "pulsecheck.infrastructure.token-store=Redis",
                        "pulsecheck.infrastructure.email-provider=Smtp"
                )
                .run(context -> {
                    assertThat(context).hasSingleBean(TokenBlacklistStore.class);
                    assertThat(context.getBean(TokenBlacklistStore.class)).isInstanceOf(RedisTokenBlacklistStore.class);
                    assertThat(context.getBean(RefreshTokenStore.class)).isInstanceOf(RedisRefreshTokenStore.class);
                    assertThat(context.getBean(PasswordResetTokenStore.class)).isInstanceOf(RedisPasswordResetTokenStore.class);
                    assertThat(context.getBean(SseTicketStore.class)).isInstanceOf(RedisSseTicketStore.class);
                    assertThat(context.getBean(RateLimiterStore.class)).isInstanceOf(RedisRateLimiterStore.class);
                    assertThat(context.getBean(MonitorCacheStore.class)).isInstanceOf(RedisMonitorCacheStore.class);
                    assertThat(context.getBean(PasswordResetNotifier.class)).isInstanceOf(SmtpPasswordResetNotifier.class);
                });
    }
}
