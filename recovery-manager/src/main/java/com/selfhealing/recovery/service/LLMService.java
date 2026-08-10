package com.selfhealing.recovery.service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class LLMService {

    private final RestTemplate restTemplate;
    private final String ollamaUrl;
    private final String ollamaModel;
    
    public LLMService(
            @Value("${ollama.url:http://host.docker.internal:11434/api/generate}") String ollamaUrl,
            @Value("${ollama.model:llama3}") String ollamaModel,
            @Value("${ollama.connect-timeout-ms:5000}") int connectTimeoutMs,
            @Value("${ollama.read-timeout-ms:60000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.restTemplate = new RestTemplate(factory);
        this.ollamaUrl = ollamaUrl;
        this.ollamaModel = ollamaModel;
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

        String trimmedLogs = trimLogsForPrompt(logs);

        String prompt = "You are an expert SRE / Platform Engineer. Analyze these logs for the microservice '" + serviceName + "' and write a detailed incident post-mortem in Markdown format.\n\n" +
                "MICROSERVICE: " + serviceName + "\n" +
                "LOGS:\n" + logs + "\n\n" +
            "Use the log evidence directly. Do not invent facts that are not present in the logs. If the logs are sparse, say so explicitly and explain the most likely failure mode from the available evidence.\n\n" +
            "Produce the report using exactly these sections:\n" +
                "## 🚨 Incident Summary\n" +
                "(Describe what failed and when it was detected)\n\n" +
                "## 🔍 Root Cause Analysis\n" +
                "(Highlight specific stack traces or error logs, explain the underlying issue)\n\n" +
                "## ⚡ Action Taken (Self-Healing)\n" +
                "(Describe the automated container restart execution)\n\n" +
                "## 🛡️ Preventative Recommendations\n" +
                "(Provide 2-3 code or architectural fixes to prevent this in the future)\n\n" +
            "Use short, concrete bullets or sentences where helpful. Keep the tone professional and clean.\n\n" +
            "Relevant log excerpt:\n" + trimmedLogs;

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", ollamaModel);
        requestBody.put("prompt", prompt);
        requestBody.put("stream", false);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            System.out.println("🤖 Contacting Ollama for AI Post-Mortem generation on: " + serviceName);
            Map<String, Object> response = restTemplate.postForObject(ollamaUrl, entity, Map.class);
            if (response != null) {
                Object responseText = response.get("response");
                if (responseText != null) {
                    String markdown = responseText.toString().trim();
                    if (!markdown.isEmpty()) {
                        return markdown;
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("❌ Failed to reach Ollama: " + e.getMessage());
        }
        
        // Return a backup template if the LLM is offline, unreachable, or returned empty output.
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
        String normalized = markdown == null ? "" : markdown.toLowerCase();
        if (normalized.contains("nullpointerexception")) return "NullPointerException";
        if (normalized.contains("outofmemoryerror")) return "OutOfMemoryError";
        if (normalized.contains("timeoutexception") || normalized.contains("timeout")) return "ConnectionTimeout";
        if (normalized.contains("connection refused")) return "ConnectionRefused";
        if (normalized.contains("error")) return "ApplicationError";
        return "UncaughtException";
    }

    private String generateBackupPostMortem(String serviceName, String logs) {
        String cause = extractRootCause(logs);
        String evidence = summarizeLogEvidence(logs);
        return "## 🚨 Incident Summary\n" +
                "The microservice `" + serviceName + "` was flagged as **DOWN** by the Health Monitor.\n\n" +
                "## 🔍 Root Cause Analysis\n" +
                "**Detected Symptom**: `" + cause + "`\n" +
                evidence + "\n\n" +
                "## ⚡ Action Taken (Self-Healing)\n" +
                "The Recovery Manager executed `docker restart " + serviceName + "` to automatically bring the service back online.\n\n" +
                "## 🛡️ Preventative Recommendations\n" +
                "1. Implement proper exception handling for `" + cause + "`.\n" +
                "2. Set up resilience4j circuit breakers to prevent cascading dependency failure.";
    }

    private String trimLogsForPrompt(String logs) {
        String normalizedLogs = logs.trim();
        int maxChars = 5000;
        if (normalizedLogs.length() <= maxChars) {
            return normalizedLogs;
        }
        return normalizedLogs.substring(normalizedLogs.length() - maxChars);
    }

    private String summarizeLogEvidence(String logs) {
        if (logs == null || logs.trim().isEmpty() || "No diagnostic logs captured.".equals(logs.trim())) {
            return "No diagnostic logs were captured, so the report is based on the recovery event itself.";
        }

        StringBuilder evidence = new StringBuilder("Evidence observed in logs: ");
        String[] lines = logs.split("\\r?\\n");
        int matches = 0;
        for (String line : lines) {
            String lower = line.toLowerCase();
            if (lower.contains("error") || lower.contains("exception") || lower.contains("fail") || lower.contains("timeout") || lower.contains("refused") || lower.contains("connection")) {
                if (matches > 0) {
                    evidence.append(" | ");
                }
                evidence.append(line.trim());
                matches++;
            }
            if (matches >= 3) {
                break;
            }
        }

        if (matches == 0) {
            return "The logs did not contain an obvious exception signature, which usually points to a health-check or dependency timeout rather than an application crash.";
        }

        return evidence.toString();
    }
}
