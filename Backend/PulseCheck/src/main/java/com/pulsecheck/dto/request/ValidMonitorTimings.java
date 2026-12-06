package com.pulsecheck.dto.request;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = MonitorTimingsValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidMonitorTimings {

    String message() default "El timeout en milisegundos debe ser menor al intervalo de chequeo";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
