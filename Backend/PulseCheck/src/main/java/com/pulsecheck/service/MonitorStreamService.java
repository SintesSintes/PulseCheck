package com.pulsecheck.service;

import com.pulsecheck.dto.response.MonitorCheckEvent;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

public interface MonitorStreamService {

    Flux<ServerSentEvent<MonitorCheckEvent>> subscribe();
}
