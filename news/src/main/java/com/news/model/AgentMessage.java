package com.news.model;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AgentMessage {

    private String id = UUID.randomUUID().toString();
    private String fromAgent;
    private String toAgent;
    private MessageType type;
    private String subject;
    private String content;
    private Map<String, Object> metadata = new HashMap<>();
    private LocalDateTime timestamp = LocalDateTime.now();
    private boolean read = false;

    public enum MessageType {
        TASK_ASSIGNMENT,
        TASK_UPDATE,
        CONTENT_SUBMIT,
        REVIEW_REQUEST,
        REVIEW_FEEDBACK,
        DATA_REQUEST,
        DATA_RESPONSE,
        ALERT,
        INFO,
        HEARTBEAT
    }

    public AgentMessage() {}

    public AgentMessage(String fromAgent, String toAgent, MessageType type, String subject, String content) {
        this.fromAgent = fromAgent;
        this.toAgent = toAgent;
        this.type = type;
        this.subject = subject;
        this.content = content;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getFromAgent() { return fromAgent; }
    public void setFromAgent(String fromAgent) { this.fromAgent = fromAgent; }

    public String getToAgent() { return toAgent; }
    public void setToAgent(String toAgent) { this.toAgent = toAgent; }

    public MessageType getType() { return type; }
    public void setType(MessageType type) { this.type = type; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }

    public void addMetadata(String key, Object value) {
        this.metadata.put(key, value);
    }
}
