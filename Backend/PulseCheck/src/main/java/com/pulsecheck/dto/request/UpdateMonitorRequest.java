package com.pulsecheck.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@ValidMonitorTimings
public record UpdateMonitorRequest(
        @NotBlank(message = "El nombre del monitor es obligatorio")
        @Size(min = 2, max = 100, message = "El nombre del monitor debe tener entre 2 y 100 caracteres")
        String name,

        @NotBlank(message = "La URL es obligatoria")
        @Size(max = 2048, message = "La URL no puede superar los 2048 caracteres")
        String url,

        @NotNull(message = "El intervalo de chequeo es obligatorio")
        @Min(value = 10, message = "El intervalo mínimo es de 10 segundos")
        @Max(value = 3600, message = "El intervalo máximo es de 3600 segundos")
        Integer intervalSeconds,

        @NotNull(message = "El timeout es obligatorio")
        @Min(value = 500, message = "El timeout mínimo es de 500 ms")
        @Max(value = 30000, message = "El timeout máximo es de 30000 ms")
        Integer timeoutMs,

        @Min(value = 100, message = "El código HTTP esperado debe estar entre 100 y 599")
        @Max(value = 599, message = "El código HTTP esperado debe estar entre 100 y 599")
        Integer expectedStatusCode
) implements MonitorTimingAware {
    private static final int DEFAULT_EXPECTED_STATUS_CODE = 200;

    public UpdateMonitorRequest {
        if (expectedStatusCode == null) {
            expectedStatusCode = DEFAULT_EXPECTED_STATUS_CODE;
        }
    }
}
