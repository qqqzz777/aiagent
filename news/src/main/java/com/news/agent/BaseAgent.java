package com.news.agent;

import com.news.model.AgentMessage;
import com.news.model.AgentRole;
import com.news.model.AgentTask;
import com.news.model.TaskStatus;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

public abstract class BaseAgent {

    protected String name;
    protected AgentRole role;
    protected CommunicationBus communicationBus;
    protected LLMService llmService;
    protected boolean active = true;

    public BaseAgent(String name, AgentRole role, CommunicationBus communicationBus, LLMService llmService) {
        this.name = name;
        this.role = role;
        this.communicationBus = communicationBus;
        this.llmService = llmService;
        this.communicationBus.registerAgent(this);
    }

    public abstract CompletableFuture<String> executeTask(AgentTask task);

    public void sendMessage(String toAgent, AgentMessage.MessageType type, String subject, String content) {
        AgentMessage message = new AgentMessage(name, toAgent, type, subject, content);
        communicationBus.send(message);
    }

    public void broadcastMessage(AgentMessage.MessageType type, String subject, String content) {
        AgentMessage message = new AgentMessage(name, "ALL", type, subject, content);
        communicationBus.broadcast(message);
    }

    protected void updateTaskStatus(AgentTask task, TaskStatus status) {
        task.setStatus(status);
        task.setUpdatedAt(LocalDateTime.now());
        if (status == TaskStatus.IN_PROGRESS && task.getStartedAt() == null) {
            task.setStartedAt(LocalDateTime.now());
        }
        if (status == TaskStatus.COMPLETED || status == TaskStatus.FAILED) {
            task.setCompletedAt(LocalDateTime.now());
        }
    }

    protected String buildPrompt(String systemRole, String userInstruction) {
        return String.format("""
            你是一个专业的%s。
            你的职责: %s

            请根据以下指令执行任务:
            %s

            请以JSON格式返回结果。
            """, role.getDisplayName(), role.getDescription(), userInstruction);
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public AgentRole getRole() { return role; }
    public void setRole(AgentRole role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return String.format("[%s] %s", role.name(), name);
    }
}
