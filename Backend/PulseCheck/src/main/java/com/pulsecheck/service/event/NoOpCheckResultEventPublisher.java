package com.pulsecheck.service.event;

import com.pulsecheck.entity.CheckResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(value = CheckResultEventPublisher.class, ignored = NoOpCheckResultEventPublisher.class)
public class NoOpCheckResultEventPublisher implements CheckResultEventPublisher {

    @Override
    public void publish(CheckResult checkResult) {
    }
}
