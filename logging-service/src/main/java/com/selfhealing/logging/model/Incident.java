package com.selfhealing.logging.model;

import java.time.LocalDateTime;

public class Incident {
    private String id;
    private String serviceName;
    private LocalDateTime timestamp;
    private String rootCause;
    private String markdownContent;

    public Incident() {
    }

    public Incident(String id, String serviceName, LocalDateTime timestamp, String rootCause, String markdownContent) {
        this.id = id;
        this.serviceName = serviceName;
        this.timestamp = timestamp;
        this.rootCause = rootCause;
        this.markdownContent = markdownContent;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getRootCause() {
        return rootCause;
    }

    public void setRootCause(String rootCause) {
        this.rootCause = rootCause;
    }

    public String getMarkdownContent() {
        return markdownContent;
    }

    public void setMarkdownContent(String markdownContent) {
        this.markdownContent = markdownContent;
    }
}
