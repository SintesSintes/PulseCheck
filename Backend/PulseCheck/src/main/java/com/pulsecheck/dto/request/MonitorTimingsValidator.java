package com.pulsecheck.dto.request;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class MonitorTimingsValidator implements ConstraintValidator<ValidMonitorTimings, MonitorTimingAware> {

    @Override
    public boolean isValid(MonitorTimingAware value, ConstraintValidatorContext context) {
        if (value == null || value.intervalSeconds() == null || value.timeoutMs() == null) {
            return true;
        }
        long intervalMs = value.intervalSeconds() * 1000L;
        if (value.timeoutMs() < intervalMs) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("timeoutMs")
                .addConstraintViolation();
        return false;
    }
}
