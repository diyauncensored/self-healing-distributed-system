package com.selfhealing.recovery.service;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

@Service
public class LLMService {

    private final RestTemplate restTemplate;
    
    public LLMService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000); // Fall back to backup report if Ollama takes >15s
        this.restTemplate = new RestTemplate(factory);
    }
    
    // Address to access Host machine's Ollama from inside Docker container
    private static final String OLLAMA_URL = "http://host.docker.internal:11434/api/generate";
    private static final String LOGGING_INCIDENT_URL = "http://logging-service:8085/api/incidents";

    /**
     * Retrieve the last 100 lines of logs from a Docker container
     */
    public String getContainerLogs(String containerName) {
        StringBuilder logs = new StringBuilder();
        try {
            ProcessBuilder pb = new ProcessBuilder("docker", "logs", "--tail", "100", containerName);
            Process process = pb.start();
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    logs.append(line).append("\n");
                }
            }
            
            try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = errorReader.readLine()) != null) {
                    logs.append(line).append("\n");
                }
            }
            
            process.waitFor();
        } catch (Exception e) {
            logs.append("Failed to fetch logs: ").append(e.getMessage());
        }
        return logs.toString();
    }

    /**
     * Query local Ollama instance to analyze logs and generate a Post-Mortem markdown
     */
    public String generatePostMortem(String serviceName, String logs) {
        if (logs == null || logs.trim().isEmpty()) {
            logs = "No diagnostic logs captured.";
        }

        String prompt = "You are an expert SRE / Platform Engineer. Analyze these logs for the microservice '" + serviceName + "' and write a detailed incident post-mortem in Markdown format.\n\n" +
                "MICROSERVICE: " + serviceName + "\n" +
                "LOGS:\n" + logs + "\n\n" +
                "Produce the report using exactly these sections:\n" +
                "## 🚨 Incident Summary\n" +
                "(Describe what failed and when it was detected)\n\n" +
                "## 🔍 Root Cause Analysis\n" +
                "(Highlight specific stack traces or error logs, explain the underlying issue)\n\n" +
                "## ⚡ Action Taken (Self-Healing)\n" +
                "(Describe the automated container restart execution)\n\n" +
                "## 🛡️ Preventative Recommendations\n" +
                "(Provide 2-3 code or architectural fixes to prevent this in the future)\n\n" +
                "Keep the tone professional and clean.";

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "llama3"); // Fallback-friendly model, can be overridden by users
        requestBody.put("prompt", prompt);
        requestBody.put("stream", false);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            System.out.println("🤖 Contacting Ollama for AI Post-Mortem generation on: " + serviceName);
            Map<String, Object> response = restTemplate.postForObject(OLLAMA_URL, entity, Map.class);
            if (response != null && response.containsKey("response")) {
                return (String) response.get("response");
            }
        } catch (Exception e) {
            System.err.println("❌ Failed to reach Ollama: " + e.getMessage());
        }
        
        // Return a backup template if LLM is offline/unreachable
        return generateBackupPostMortem(serviceName, logs);
    }

    /**
     * Dispatch the post-mortem report to the logging service
     */
    public void sendIncidentToLoggingService(String serviceName, String markdownContent) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("serviceName", serviceName);
        payload.put("rootCause", extractRootCause(markdownContent));
        payload.put("markdownContent", markdownContent);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);

        try {
            restTemplate.postForObject(LOGGING_INCIDENT_URL, request, String.class);
            System.out.println("📦 AI Post-Mortem successfully registered in Logging Service.");
        } catch (Exception e) {
            System.err.println("❌ Failed to send incident report to logging service: " + e.getMessage());
        }
    }

    private String extractRootCause(String markdown) {
        if (markdown.contains("NullPointerException")) return "NullPointerException";
        if (markdown.contains("OutOfMemoryError")) return "OutOfMemoryError";
        if (markdown.contains("TimeoutException") || markdown.contains("timeout")) return "ConnectionTimeout";
        if (markdown.contains("Connection refused")) return "ConnectionRefused";
        return "UncaughtException";
    }

    private String generateBackupPostMortem(String serviceName, String logs) {
        String cause = extractRootCause(logs);
        return "## 🚨 Incident Summary\n" +
                "The microservice `" + serviceName + "` was flagged as **DOWN** by the Health Monitor.\n\n" +
                "## 🔍 Root Cause Analysis\n" +
                "**Detected Symptom**: `" + cause + "`\n" +
                "A stack trace or health check timeout occurred inside the service container.\n\n" +
                "## ⚡ Action Taken (Self-Healing)\n" +
                "The Recovery Manager executed `docker restart " + serviceName + "` to automatically bring the service back online.\n\n" +
                "## 🛡️ Preventative Recommendations\n" +
                "1. Implement proper exception handling for `" + cause + "`.\n" +
                "2. Set up resilience4j circuit breakers to prevent cascading dependency failure.";
    }
}
