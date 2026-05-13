package com.news.agent;

import com.news.model.*;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;

public class CoordinatorAgent extends BaseAgent {

    private final Queue<AgentTask> taskQueue = new ConcurrentLinkedQueue<>();
    private final Map<String, AgentTask> taskMap = new ConcurrentHashMap<>();
    private final List<BaseAgent> managedAgents;

    public CoordinatorAgent(String name, AgentRole role, CommunicationBus communicationBus, LLMService llmService) {
        super(name, role, communicationBus, llmService);
        this.managedAgents = new ArrayList<>();
    }

    @Override
    public CompletableFuture<String> executeTask(AgentTask task) {
        return CompletableFuture.supplyAsync(() -> {
            updateTaskStatus(task, TaskStatus.IN_PROGRESS);
            taskQueue.add(task);
            taskMap.put(task.getId(), task);

            List<AgentTask> subTasks = decomposeTask(task);
            for (AgentTask subTask : subTasks) {
                BaseAgent agent = findBestAgent(subTask.getAssignedRole());
                if (agent != null) {
                    subTask.setParentTaskId(task.getId());
                    taskMap.put(subTask.getId(), subTask);
                    agent.executeTask(subTask);
                    sendMessage(agent.getName(), AgentMessage.MessageType.TASK_ASSIGNMENT,
                            "新任务分配",
                            String.format("请执行: %s", subTask.getTitle()));
                }
            }

            updateTaskStatus(task, TaskStatus.COMPLETED);
            task.setResult(String.format("协调任务完成，已分发 %d 个子任务", subTasks.size()));
            return task.getResult();
        });
    }

    private List<AgentTask> decomposeTask(AgentTask parentTask) {
        List<AgentTask> subTasks = new ArrayList<>();

        AgentTask collect = new AgentTask();
        collect.setTitle("采集: " + parentTask.getTitle());
        collect.setDescription("采集与 " + parentTask.getTitle() + " 相关的新闻");
        collect.setAssignedRole(AgentRole.COLLECTOR);
        collect.setPriority(parentTask.getPriority());
        collect.setWorkflowId(parentTask.getWorkflowId());
        subTasks.add(collect);

        AgentTask edit = new AgentTask();
        edit.setTitle("编辑: " + parentTask.getTitle());
        edit.setDescription("编辑优化采集到的内容");
        edit.setAssignedRole(AgentRole.EDITOR);
        edit.setPriority(parentTask.getPriority());
        edit.setWorkflowId(parentTask.getWorkflowId());
        edit.getDependsOn().add(collect.getId());
        subTasks.add(edit);

        AgentTask analyze = new AgentTask();
        analyze.setTitle("分析: " + parentTask.getTitle());
        analyze.setDescription("对内容进行数据分析");
        analyze.setAssignedRole(AgentRole.ANALYST);
        analyze.setPriority(parentTask.getPriority());
        analyze.setWorkflowId(parentTask.getWorkflowId());
        analyze.getDependsOn().add(edit.getId());
        subTasks.add(analyze);

        AgentTask publish = new AgentTask();
        publish.setTitle("发布: " + parentTask.getTitle());
        publish.setDescription("将内容发布到各平台");
        publish.setAssignedRole(AgentRole.PUBLISHER);
        publish.setPriority(parentTask.getPriority());
        publish.setWorkflowId(parentTask.getWorkflowId());
        publish.getDependsOn().add(analyze.getId());
        subTasks.add(publish);

        return subTasks;
    }

    private BaseAgent findBestAgent(AgentRole role) {
        return managedAgents.stream()
                .filter(a -> a.getRole() == role && a.isActive())
                .findFirst()
                .orElse(null);
    }

    public void registerManagedAgent(BaseAgent agent) {
        managedAgents.add(agent);
    }

    public Map<String, AgentTask> getAllTasks() {
        return new HashMap<>(taskMap);
    }

    public List<AgentTask> getPendingTasks() {
        return taskMap.values().stream()
                .filter(t -> t.getStatus() == TaskStatus.PENDING || t.getStatus() == TaskStatus.IN_PROGRESS)
                .toList();
    }

    public List<AgentTask> getCompletedTasks() {
        return taskMap.values().stream()
                .filter(t -> t.getStatus() == TaskStatus.COMPLETED)
                .toList();
    }
}
