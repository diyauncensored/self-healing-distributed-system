package com.selfhealing.gateway.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Proxy controller that fetches AI post-mortem incidents from the
 * logging-service and serves them to the dashboard frontend.
 */
@RestController
@RequestMapping("/api/incidents")
@CrossOrigin(origins = "*")
public class IncidentProxyController {

    private final WebClient webClient;

    public IncidentProxyController() {
        this.webClient = WebClient.builder()
                .baseUrl("http://logging-service:8085")
                .build();
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<String> getIncidents() {
        return webClient.get()
                .uri("/api/incidents")
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .bodyToMono(String.class)
                .onErrorReturn("[]");
    }
}
