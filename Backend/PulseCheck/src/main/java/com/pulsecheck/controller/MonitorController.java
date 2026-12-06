package com.pulsecheck.controller;

import com.pulsecheck.dto.request.CreateMonitorRequest;
import com.pulsecheck.dto.request.UpdateMonitorRequest;
import com.pulsecheck.dto.response.HistorySummaryResponse;
import com.pulsecheck.dto.response.MonitorResponse;
import com.pulsecheck.service.MonitorHistoryService;
import com.pulsecheck.service.MonitorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.net.URI;

@RestController
@RequestMapping("/api/monitors")
@RequiredArgsConstructor
public class MonitorController {

    private static final String MONITOR_ID_PATTERN = "^[a-zA-Z0-9_-]{1,64}$";
    private static final String MONITOR_ID_MESSAGE = "El identificador del monitor tiene un formato inválido";

    private final MonitorService monitorService;
    private final MonitorHistoryService monitorHistoryService;

    @PostMapping
    public Mono<ResponseEntity<MonitorResponse>> create(@Valid @RequestBody CreateMonitorRequest request) {
        return monitorService.create(request)
                .map(response -> ResponseEntity
                        .created(URI.create("/api/monitors/" + response.id()))
                        .body(response));
    }

    @GetMapping
    public Flux<MonitorResponse> findAll() {
        return monitorService.findAll();
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<MonitorResponse>> findById(
            @PathVariable @Pattern(regexp = MONITOR_ID_PATTERN, message = MONITOR_ID_MESSAGE) String id) {
        return monitorService.findById(id)
                .map(ResponseEntity::ok);
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<MonitorResponse>> update(
            @PathVariable @Pattern(regexp = MONITOR_ID_PATTERN, message = MONITOR_ID_MESSAGE) String id,
            @Valid @RequestBody UpdateMonitorRequest request) {
        return monitorService.update(id, request)
                .map(ResponseEntity::ok);
    }

    @PatchMapping("/{id}/toggle")
    public Mono<ResponseEntity<MonitorResponse>> toggle(
            @PathVariable @Pattern(regexp = MONITOR_ID_PATTERN, message = MONITOR_ID_MESSAGE) String id) {
        return monitorService.toggle(id)
                .map(ResponseEntity::ok);
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(
            @PathVariable @Pattern(regexp = MONITOR_ID_PATTERN, message = MONITOR_ID_MESSAGE) String id) {
        return monitorService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}/history")
    public Mono<ResponseEntity<HistorySummaryResponse>> getHistory(
            @PathVariable @Pattern(regexp = MONITOR_ID_PATTERN, message = MONITOR_ID_MESSAGE) String id,
            @RequestParam(name = "limit", required = false) Integer limit) {
        return monitorHistoryService.getHistory(id, limit)
                .map(ResponseEntity::ok);
    }
}
