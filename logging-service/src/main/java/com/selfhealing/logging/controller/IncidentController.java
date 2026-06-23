package com.selfhealing.logging.controller;

import com.selfhealing.logging.model.Incident;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/incidents")
@CrossOrigin(origins = "*")
public class IncidentController {

    // Thread-safe in-memory store for incidents
    private static final List<Incident> incidents = new CopyOnWriteArrayList<>();

    @PostMapping
    public ResponseEntity<Incident> createIncident(@RequestBody Incident incident) {
        if (incident.getId() == null) {
            incident.setId(UUID.randomUUID().toString());
        }
        if (incident.getTimestamp() == null) {
            incident.setTimestamp(LocalDateTime.now());
        }
        incidents.add(incident);
        System.out.println("⚠️ NEW AI POST-MORTEM REGISTERED FOR SERVICE: " + incident.getServiceName());
        return ResponseEntity.ok(incident);
    }

    @GetMapping
    public ResponseEntity<List<Incident>> getAllIncidents() {
        // Return incidents newest first
        List<Incident> sortedIncidents = new ArrayList<>(incidents);
        Collections.reverse(sortedIncidents);
        return ResponseEntity.ok(sortedIncidents);
    }
}
