package com.pulsecheck.mapper;

import com.pulsecheck.dto.response.CheckResultResponse;
import com.pulsecheck.dto.response.MonitorCheckEvent;
import com.pulsecheck.entity.CheckResult;
import com.pulsecheck.entity.MonitorStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CheckResultMapperTest {

    private final CheckResultMapper mapper = new CheckResultMapper();

    @Test
    void shouldMapCheckResultEntityToResponse() {
        Instant now = Instant.parse("2026-12-03T03:00:00Z");
        CheckResult entity = CheckResult.builder()
                .id("chk-1")
                .monitorId("mon-1")
                .status(MonitorStatus.DOWN)
                .httpStatusCode(503)
                .latencyMs(180L)
                .errorMessage("Código HTTP inesperado: 503 (esperado 200)")
                .checkedAt(now)
                .build();

        CheckResultResponse response = mapper.toResponse(entity);

        assertThat(response.id()).isEqualTo("chk-1");
        assertThat(response.monitorId()).isEqualTo("mon-1");
        assertThat(response.status()).isEqualTo(MonitorStatus.DOWN);
        assertThat(response.httpStatusCode()).isEqualTo(503);
        assertThat(response.latencyMs()).isEqualTo(180L);
        assertThat(response.errorMessage()).isEqualTo("Código HTTP inesperado: 503 (esperado 200)");
        assertThat(response.checkedAt()).isEqualTo(now);
    }

    @Test
    void shouldMapCheckResultEntityToMonitorCheckEvent() {
        Instant now = Instant.parse("2026-12-06T03:00:00Z");
        CheckResult entity = CheckResult.builder()
                .id("chk-2")
                .monitorId("mon-2")
                .status(MonitorStatus.UP)
                .httpStatusCode(200)
                .latencyMs(42L)
                .checkedAt(now)
                .build();

        MonitorCheckEvent event = mapper.toEvent(entity);

        assertThat(event.monitorId()).isEqualTo("mon-2");
        assertThat(event.status()).isEqualTo(MonitorStatus.UP);
        assertThat(event.httpStatusCode()).isEqualTo(200);
        assertThat(event.latencyMs()).isEqualTo(42L);
        assertThat(event.checkedAt()).isEqualTo(now);
    }
}
