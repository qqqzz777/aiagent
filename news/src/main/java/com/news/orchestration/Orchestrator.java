package com.news.orchestration;

import com.news.agent.AgentRegistry;
import com.news.agent.BaseAgent;
import com.news.model.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Orchestrator {

    private final AgentRegistry agentRegistry;
    private final CommunicationBus communicationBus;
    private final Map<String, AgentTask> activeTasks = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<String>> taskFutures = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public Orchestrator(AgentRegistry agentRegistry, CommunicationBus communicationBus) {
        this.agentRegistry = agentRegistry;
        this.communicationBus = communicationBus;
    }

    public String submitTask(String title, String description, AgentRole role, Integer priority) {
        AgentTask task = new AgentTask();
        task.setTitle(title);
        task.setDescription(description);
        task.setAssignedRole(role);
        task.setPriority(priority != null ? priority : 5);
        task.setStatus(TaskStatus.PENDING);

        activeTasks.put(task.getId(), task);
        dispatchTask(task);
        return task.getId();
    }

    public String submitWorkflowTask(String title, String description, Integer priority) {
        return submitTask(title, description, AgentRole.COORDINATOR, priority);
    }

    private void dispatchTask(AgentTask task) {
        BaseAgent agent = agentRegistry.getAvailableAgent(task.getAssignedRole());
        if (agent == null) {
            task.setStatus(TaskStatus.FAILED);
            task.setErrorMessage("没有可用的 " + task.getAssignedRole().getDisplayName() + " Agent");
            return;
        }

        task.setStatus(TaskStatus.ASSIGNED);
        CompletableFuture<String> future = agent.executeTask(task);
        taskFutures.put(task.getId(), future);

        future.thenAccept(result -> {
            task.setResult(result);
            task.setStatus(TaskStatus.COMPLETED);
        }).exceptionally(ex -> {
            task.setStatus(TaskStatus.FAILED);
            task.setErrorMessage(ex.getMessage());
            return null;
        });
    }

    public String submitAndWait(String title, String description, AgentRole role) {
        String taskId = submitTask(title, description, role, 5);
        CompletableFuture<String> future = taskFutures.get(taskId);
        if (future != null) {
            try {
                future.join();
            } catch (Exception e) {
                AgentTask task = activeTasks.get(taskId);
                if (task != null) {
                    task.setStatus(TaskStatus.FAILED);
                    task.setErrorMessage(e.getMessage());
                }
            }
        }
        return taskId;
    }

    public List<AgentTask> getAllActiveTasks() {
        return new ArrayList<>(activeTasks.values());
    }

    public List<AgentTask> getTasksByStatus(TaskStatus status) {
        return activeTasks.values().stream()
                .filter(t -> t.getStatus() == status)
                .toList();
    }

    public AgentTask getTask(String taskId) {
        return activeTasks.get(taskId);
    }

    public void cancelTask(String taskId) {
        AgentTask task = activeTasks.get(taskId);
        if (task != null && task.getStatus() != TaskStatus.COMPLETED) {
            CompletableFuture<String> future = taskFutures.get(taskId);
            if (future != null) {
                future.cancel(true);
            }
            task.setStatus(TaskStatus.CANCELLED);
        }
    }

    public Map<String, Object> getSystemStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("totalAgents", agentRegistry.getAgentCount());
        status.put("activeTasks", activeTasks.size());
        status.put("pendingTasks", getTasksByStatus(TaskStatus.PENDING).size());
        status.put("inProgressTasks", getTasksByStatus(TaskStatus.IN_PROGRESS).size());
        status.put("completedTasks", getTasksByStatus(TaskStatus.COMPLETED).size());
        status.put("failedTasks", getTasksByStatus(TaskStatus.FAILED).size());
        status.put("messageQueueSize", communicationBus.getQueueSize());
        status.put("agentInboxSizes", communicationBus.getInboxSizes());
        return status;
    }

    public void shutdown() {
        executor.shutdown();
        communicationBus.shutdown();
    }
}
