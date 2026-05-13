package com.news;

import com.news.agent.AgentRegistry;
import com.news.model.AgentRole;
import com.news.model.Workflow;
import com.news.orchestration.CommunicationBus;
import com.news.orchestration.Orchestrator;
import com.news.orchestration.WorkflowEngine;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class NewsApplication {

    private final Orchestrator orchestrator;
    private final WorkflowEngine workflowEngine;
    private final AgentRegistry agentRegistry;
    private final CommunicationBus communicationBus;

    public NewsApplication(Orchestrator orchestrator, WorkflowEngine workflowEngine,
                           AgentRegistry agentRegistry, CommunicationBus communicationBus) {
        this.orchestrator = orchestrator;
        this.workflowEngine = workflowEngine;
        this.agentRegistry = agentRegistry;
        this.communicationBus = communicationBus;
    }

    public static void main(String[] args) {
        SpringApplication.run(NewsApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        System.out.println("=============================================");
        System.out.println("  多Agent协同运营自动化系统 已启动!");
        System.out.println("=============================================");
        System.out.println("  已注册Agent: " + agentRegistry.getAgentCount() + " 个");
        System.out.println("  API地址: http://localhost:8080");
        System.out.println("---------------------------------------------");
        System.out.println("  Agent列表:");
        agentRegistry.getAllAgents().forEach(agent ->
                System.out.println("    [" + agent.getRole().getDisplayName() + "] " + agent.getName())
        );
        System.out.println("=============================================");

        demoRun();
    }

    private void demoRun() {
        System.out.println("\n>>> 运行演示任务...\n");

        String taskId = orchestrator.submitWorkflowTask(
                "AI技术最新进展",
                "采集并分析AI领域的最新动态，完成多平台发布",
                8
        );
        System.out.println("已提交演示任务: " + taskId);

        Workflow demoWorkflow = workflowEngine.createStandardNewsWorkflow("科技前沿日报");
        workflowEngine.executeWorkflow(demoWorkflow.getId());
        System.out.println("已启动演示工作流: " + demoWorkflow.getId());

        orchestrator.submitTask(
                "社交媒体热点追踪",
                "追踪今日社交媒体热点话题",
                AgentRole.COLLECTOR,
                7
        );

        orchestrator.submitTask(
                "用户体验数据分析",
                "分析近期内容的用户互动数据",
                AgentRole.ANALYST,
                6
        );
    }
}
