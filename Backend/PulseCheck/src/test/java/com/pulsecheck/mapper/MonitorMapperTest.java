package com.pulsecheck.mapper;

import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.entity.Monitor;
import com.pulsecheck.entity.MonitorStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class MonitorMapperTest {

    private final MonitorMapper monitorMapper = new MonitorMapper();

    @Test
    void shouldMapAllFieldsToMonitorResponse() {
        Instant now = Instant.parse("2026-12-03T02:00:00Z");
        Monitor monitor = Monitor.builder()
                .id("mon-1")
                .name("Auth API")
                .url("https://api.pulsecheck.io/health")
                .intervalSeconds(30)
                .timeoutMs(2000)
                .expectedStatusCode(200)
                .active(true)
                .lastStatus(MonitorStatus.UP)
                .lastLatencyMs(45L)
                .lastCheckedAt(now)
                .createdAt(now.minusSeconds(60))
                .updatedAt(now)
                .build();

        MonitorResponse response = monitorMapper.toResponse(monitor);

        assertThat(response.id()).isEqualTo("mon-1");
        assertThat(response.name()).isEqualTo("Auth API");
        assertThat(response.url()).isEqualTo("https://api.pulsecheck.io/health");
        assertThat(response.intervalSeconds()).isEqualTo(30);
        assertThat(response.timeoutMs()).isEqualTo(2000);
        assertThat(response.expectedStatusCode()).isEqualTo(200);
        assertThat(response.active()).isTrue();
        assertThat(response.lastStatus()).isEqualTo(MonitorStatus.UP);
        assertThat(response.lastLatencyMs()).isEqualTo(45L);
        assertThat(response.lastCheckedAt()).isEqualTo(now);
        assertThat(response.createdAt()).isEqualTo(now.minusSeconds(60));
        assertThat(response.updatedAt()).isEqualTo(now);
    }
}
