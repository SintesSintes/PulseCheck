package com.pulsecheck.mapper;

import com.pulsecheck.dto.response.CheckResultResponse;
import com.pulsecheck.dto.response.MonitorCheckEvent;
import com.pulsecheck.entity.CheckResult;
import org.springframework.stereotype.Component;

@Component
public class CheckResultMapper {

    public CheckResultResponse toResponse(CheckResult checkResult) {
        return new CheckResultResponse(
                checkResult.getId(),
                checkResult.getMonitorId(),
                checkResult.getStatus(),
                checkResult.getHttpStatusCode(),
                checkResult.getLatencyMs(),
                checkResult.getErrorMessage(),
                checkResult.getCheckedAt()
        );
    }

    public MonitorCheckEvent toEvent(CheckResult checkResult) {
        return new MonitorCheckEvent(
                checkResult.getMonitorId(),
                checkResult.getStatus(),
                checkResult.getHttpStatusCode(),
                checkResult.getLatencyMs(),
                checkResult.getCheckedAt()
        );
    }
}
