package com.news.orchestration;

import com.news.agent.AgentRegistry;
import com.news.agent.BaseAgent;
import com.news.model.*;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WorkflowEngine {

    private final AgentRegistry agentRegistry;
    private final CommunicationBus communicationBus;
    private final Map<String, Workflow> activeWorkflows = new ConcurrentHashMap<>();

    public WorkflowEngine(AgentRegistry agentRegistry, CommunicationBus communicationBus) {
        this.agentRegistry = agentRegistry;
        this.communicationBus = communicationBus;
    }

    public Workflow createWorkflow(String name, String description) {
        Workflow workflow = new Workflow();
        workflow.setName(name);
        workflow.setDescription(description);
        workflow.setStatus(Workflow.WorkflowStatus.DRAFT);
        activeWorkflows.put(workflow.getId(), workflow);
        return workflow;
    }

    public void addStep(String workflowId, String name, AgentRole role, String instruction, int order) {
        Workflow workflow = activeWorkflows.get(workflowId);
        if (workflow == null) return;

        Workflow.WorkflowStep step = new Workflow.WorkflowStep();
        step.setStepId(UUID.randomUUID().toString());
        step.setName(name);
        step.setRole(role);
        step.setInstruction(instruction);
        step.setOrderIndex(order);
        step.setStatus(TaskStatus.PENDING);
        workflow.getSteps().add(step);
    }

    public void executeWorkflow(String workflowId) {
        Workflow workflow = activeWorkflows.get(workflowId);
        if (workflow == null || workflow.getStatus() == Workflow.WorkflowStatus.RUNNING) return;

        workflow.setStatus(Workflow.WorkflowStatus.RUNNING);
        workflow.setStartedAt(java.time.LocalDateTime.now());

        workflow.getSteps().stream()
                .sorted((s1, s2) -> Integer.compare(s1.getOrderIndex(), s2.getOrderIndex()))
                .forEach(step -> executeStep(workflow, step));
    }

    private void executeStep(Workflow workflow, Workflow.WorkflowStep step) {
        step.setStatus(TaskStatus.IN_PROGRESS);
        workflow.setCurrentStepId(step.getStepId());

        BaseAgent agent = agentRegistry.getAvailableAgent(step.getRole());
        if (agent == null) {
            step.setStatus(TaskStatus.FAILED);
            step.setResult("没有可用的 " + step.getRole().getDisplayName() + " Agent");
            workflow.setStatus(Workflow.WorkflowStatus.FAILED);
            return;
        }

        AgentTask task = new AgentTask();
        task.setTitle(step.getName() + " - " + workflow.getName());
        task.setDescription(step.getInstruction());
        task.setAssignedRole(step.getRole());
        task.setWorkflowId(workflow.getId());

        try {
            agent.executeTask(task).join();
            step.setStatus(TaskStatus.COMPLETED);
            step.setResult(task.getResult() != null ? task.getResult() : "步骤完成");
        } catch (Exception e) {
            step.setStatus(TaskStatus.FAILED);
            step.setResult("步骤失败: " + e.getMessage());
            workflow.setStatus(Workflow.WorkflowStatus.FAILED);
            return;
        }

        boolean allCompleted = workflow.getSteps().stream()
                .allMatch(s -> s.getStatus() == TaskStatus.COMPLETED);
        if (allCompleted) {
            workflow.setStatus(Workflow.WorkflowStatus.COMPLETED);
            workflow.setFinishedAt(java.time.LocalDateTime.now());
        }
    }

    public Workflow getWorkflow(String workflowId) {
        return activeWorkflows.get(workflowId);
    }

    public Map<String, Workflow> getAllWorkflows() {
        return Map.copyOf(activeWorkflows);
    }

    public Workflow createStandardNewsWorkflow(String topic) {
        Workflow workflow = createWorkflow("新闻运营流程-" + topic, "针对 '" + topic + "' 的多Agent协同运营流程");

        addStep(workflow.getId(), "新闻采集", AgentRole.COLLECTOR,
                "采集与 " + topic + " 相关的最新新闻资讯，包括科技、商业、社会等多维度信息，并分类整理", 1);

        addStep(workflow.getId(), "内容编辑", AgentRole.EDITOR,
                "对采集到的新闻进行专业编辑，优化标题和内容结构，确保信息准确性和可读性", 2);

        addStep(workflow.getId(), "数据分析", AgentRole.ANALYST,
                "分析新闻内容的情感倾向、传播趋势、受众画像，生成数据分析报告", 3);

        addStep(workflow.getId(), "多平台发布", AgentRole.PUBLISHER,
                "将编辑完成的内容适配各平台规范，同步发布到微信公众号、微博、知乎等渠道", 4);

        return workflow;
    }
}
