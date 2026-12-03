package com.pulsecheck.service.event;

import com.pulsecheck.entity.CheckResult;

public interface CheckResultEventPublisher {

    void publish(CheckResult checkResult);
}
