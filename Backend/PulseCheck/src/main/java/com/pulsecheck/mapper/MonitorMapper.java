package com.pulsecheck.mapper;

import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.entity.Monitor;
import org.springframework.stereotype.Component;

@Component
public class MonitorMapper {

    public MonitorResponse toResponse(Monitor monitor) {
        return new MonitorResponse(
                monitor.getId(),
                monitor.getName(),
                monitor.getUrl(),
                monitor.getIntervalSeconds(),
                monitor.getTimeoutMs(),
                monitor.getExpectedStatusCode(),
                monitor.isActive(),
                monitor.getLastStatus(),
                monitor.getLastLatencyMs(),
                monitor.getLastCheckedAt(),
                monitor.getCreatedAt(),
                monitor.getUpdatedAt()
        );
    }
}
