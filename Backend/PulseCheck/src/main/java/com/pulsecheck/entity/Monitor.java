package com.pulsecheck.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Objects;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "monitors")
public class Monitor {

    @Id
    private String id;

    private String name;

    private String url;

    private Integer intervalSeconds;

    private Integer timeoutMs;

    private Integer expectedStatusCode;

    private boolean active;

    private MonitorStatus lastStatus;

    private Long lastLatencyMs;

    private Instant lastCheckedAt;

    private Instant createdAt;

    private Instant updatedAt;

    public static Monitor createNew(
            String name,
            String normalizedUrl,
            Integer intervalSeconds,
            Integer timeoutMs,
            Integer expectedStatusCode,
            Instant now) {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(normalizedUrl, "normalizedUrl must not be null");
        Objects.requireNonNull(intervalSeconds, "intervalSeconds must not be null");
        Objects.requireNonNull(timeoutMs, "timeoutMs must not be null");
        Objects.requireNonNull(expectedStatusCode, "expectedStatusCode must not be null");
        Objects.requireNonNull(now, "now must not be null");

        return Monitor.builder()
                .name(name.trim())
                .url(normalizedUrl)
                .intervalSeconds(intervalSeconds)
                .timeoutMs(timeoutMs)
                .expectedStatusCode(expectedStatusCode)
                .active(true)
                .lastStatus(MonitorStatus.PENDING)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
