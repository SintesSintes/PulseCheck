package com.pulsecheck.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "check_results")
public class CheckResult {

    @Id
    private String id;

    private String monitorId;

    private MonitorStatus status;

    private Integer httpStatusCode;

    private Long latencyMs;

    private String errorMessage;

    private Instant checkedAt;
}
