package com.selfhealing.recovery.controller;

import com.selfhealing.recovery.service.DockerRecoveryService;
import com.selfhealing.recovery.service.KubernetesRecoveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Bridge controller that matches the URL pattern the Health Monitor calls:
 *   POST http://recovery-manager:8084/recover/{serviceName}
 *
 * The Health Monitor's docker-compose env var is:
 *   MONITOR_RECOVERY_URL=http://recovery-manager:8084/recover
 * And it calls: recoveryUrl + "/" + serviceName  (no JSON body)
 */
@RestController
public class RecoveryBridgeController {

    @Autowired
    private DockerRecoveryService dockerRecoveryService;

    @Autowired
    private KubernetesRecoveryService kubernetesRecoveryService;

    @PostMapping("/recover/{serviceName}")
    public ResponseEntity<Map<String, Object>> recoverByPath(@PathVariable String serviceName) {
        System.out.println("=== RECOVERY TRIGGERED FOR: " + serviceName + " ===");

        boolean isK8s = System.getenv("KUBERNETES_SERVICE_HOST") != null;
        boolean success;
        String message;

        if (isK8s) {
            success = kubernetesRecoveryService.recoverService(serviceName);
            message = success ? "Kubernetes recovery completed" : "Kubernetes recovery failed";
        } else {
            String result = dockerRecoveryService.restartContainer(serviceName);
            success = result.contains("Success");
            message = result;
        }

        Map<String, Object> response = new HashMap<>();
        response.put("serviceName", serviceName);
        response.put("success", success);
        response.put("message", message);
        response.put("timestamp", System.currentTimeMillis());

        return ResponseEntity.ok(response);
    }
}
