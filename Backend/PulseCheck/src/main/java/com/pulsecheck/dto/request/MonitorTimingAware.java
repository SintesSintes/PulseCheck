package com.pulsecheck.dto.request;

public interface MonitorTimingAware {

    Integer intervalSeconds();

    Integer timeoutMs();
}
