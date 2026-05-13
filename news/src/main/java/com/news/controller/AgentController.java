package com.news.controller;

import com.news.agent.AgentRegistry;
import com.news.model.*;
import com.news.orchestration.CommunicationBus;
import com.news.orchestration.Orchestrator;
import com.news.orchestration.WorkflowEngine;
import com.news.service.CrawlerService;
import com.news.service.LLMService;
import com.news.service.NewsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/agent")
@CrossOrigin(origins = "*")
public class AgentController {

    private final Orchestrator orchestrator;
    private final WorkflowEngine workflowEngine;
    private final CommunicationBus communicationBus;
    private final AgentRegistry agentRegistry;
    private final LLMService llmService;
    private final NewsService newsService;
    private final CrawlerService crawlerService;

    public AgentController(Orchestrator orchestrator, WorkflowEngine workflowEngine,
                           CommunicationBus communicationBus, AgentRegistry agentRegistry,
                           LLMService llmService, NewsService newsService,
                           CrawlerService crawlerService) {
        this.orchestrator = orchestrator;
        this.workflowEngine = workflowEngine;
        this.communicationBus = communicationBus;
        this.agentRegistry = agentRegistry;
        this.llmService = llmService;
        this.newsService = newsService;
        this.crawlerService = crawlerService;
    }

    @PostMapping("/task")
    public ResponseEntity<Map<String, Object>> submitTask(@RequestBody Map<String, Object> payload) {
        String title = (String) payload.getOrDefault("title", "未命名任务");
        String description = (String) payload.getOrDefault("description", "");
        String roleStr = (String) payload.getOrDefault("role", "COORDINATOR");
        Integer priority = payload.get("priority") != null ? ((Number) payload.get("priority")).intValue() : 5;

        AgentRole role;
        try {
            role = AgentRole.valueOf(roleStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            role = AgentRole.COORDINATOR;
        }

        String taskId = orchestrator.submitTask(title, description, role, priority);

        Map<String, Object> response = new HashMap<>();
        response.put("taskId", taskId);
        response.put("status", "SUBMITTED");
        response.put("assignedRole", role.getDisplayName());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/tasks")
    public ResponseEntity<Map<String, Object>> getTasks(@RequestParam(required = false) String status) {
        List<AgentTask> tasks;
        if (status != null && !status.isBlank()) {
            tasks = orchestrator.getTasksByStatus(TaskStatus.valueOf(status.toUpperCase()));
        } else {
            tasks = orchestrator.getAllActiveTasks();
        }

        Map<String, Object> response = new HashMap<>();
        response.put("count", tasks.size());
        response.put("tasks", tasks);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/tasks/{taskId}")
    public ResponseEntity<AgentTask> getTask(@PathVariable String taskId) {
        AgentTask task = orchestrator.getTask(taskId);
        if (task == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(task);
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Map<String, String>> cancelTask(@PathVariable String taskId) {
        orchestrator.cancelTask(taskId);
        Map<String, String> response = new HashMap<>();
        response.put("taskId", taskId);
        response.put("status", "CANCELLED");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/workflow")
    public ResponseEntity<Map<String, Object>> createWorkflow(@RequestBody Map<String, Object> payload) {
        String name = (String) payload.getOrDefault("name", "默认工作流");
        String description = (String) payload.getOrDefault("description", "");
        Workflow workflow = workflowEngine.createWorkflow(name, description);

        Map<String, Object> response = new HashMap<>();
        response.put("workflowId", workflow.getId());
        response.put("name", workflow.getName());
        response.put("status", workflow.getStatus().name());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/workflow/{workflowId}/step")
    public ResponseEntity<Map<String, Object>> addStep(@PathVariable String workflowId,
                                                        @RequestBody Map<String, Object> payload) {
        String name = (String) payload.get("name");
        String roleStr = (String) payload.get("role");
        String instruction = (String) payload.getOrDefault("instruction", "");
        Integer order = payload.get("order") != null ? ((Number) payload.get("order")).intValue() : 0;

        AgentRole role;
        try {
            role = AgentRole.valueOf(roleStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            role = AgentRole.COORDINATOR;
        }

        workflowEngine.addStep(workflowId, name, role, instruction, order);
        Workflow workflow = workflowEngine.getWorkflow(workflowId);

        Map<String, Object> response = new HashMap<>();
        response.put("workflowId", workflowId);
        response.put("steps", workflow != null ? workflow.getSteps().size() : 0);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/workflow/{workflowId}/execute")
    public ResponseEntity<Map<String, Object>> executeWorkflow(@PathVariable String workflowId) {
        workflowEngine.executeWorkflow(workflowId);
        Workflow workflow = workflowEngine.getWorkflow(workflowId);

        Map<String, Object> response = new HashMap<>();
        response.put("workflowId", workflowId);
        response.put("status", workflow != null ? workflow.getStatus().name() : "UNKNOWN");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/workflow/{workflowId}")
    public ResponseEntity<Workflow> getWorkflow(@PathVariable String workflowId) {
        Workflow workflow = workflowEngine.getWorkflow(workflowId);
        if (workflow == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(workflow);
    }

    @PostMapping("/workflow/standard")
    public ResponseEntity<Map<String, Object>> createStandardWorkflow(@RequestBody Map<String, Object> payload) {
        String topic = (String) payload.getOrDefault("topic", "AI行业动态");
        Workflow workflow = workflowEngine.createStandardNewsWorkflow(topic);
        workflowEngine.executeWorkflow(workflow.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("workflowId", workflow.getId());
        response.put("name", workflow.getName());
        response.put("topic", topic);
        response.put("status", workflow.getStatus().name());
        response.put("steps", workflow.getSteps().size());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/agents")
    public ResponseEntity<Map<String, Object>> getAgents() {
        Map<String, Object> response = new HashMap<>();
        response.put("total", agentRegistry.getAgentCount());
        response.put("agents", agentRegistry.getAllAgents().stream()
                .map(a -> Map.of("name", a.getName(), "role", a.getRole().getDisplayName(),
                        "active", a.isActive()))
                .toList());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/messages/{agentName}")
    public ResponseEntity<Map<String, Object>> getMessages(@PathVariable String agentName) {
        List<AgentMessage> messages = communicationBus.getInbox(agentName);
        Map<String, Object> response = new HashMap<>();
        response.put("agentName", agentName);
        response.put("count", messages.size());
        response.put("messages", messages);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSystemStatus() {
        Map<String, Object> status = orchestrator.getSystemStatus();
        status.put("workflows", workflowEngine.getAllWorkflows().size());
        status.put("newsArticles", newsService.getAllArticles().size());
        return ResponseEntity.ok(status);
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody Map<String, Object> payload) {
        String prompt = (String) payload.getOrDefault("prompt", "");
        String result = llmService.chat(prompt);

        Map<String, Object> response = new HashMap<>();
        response.put("prompt", prompt);
        response.put("result", result);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/crawl")
    public ResponseEntity<Map<String, Object>> crawl(@RequestBody Map<String, Object> payload) {
        String url = (String) payload.getOrDefault("url", "https://news.ycombinator.com/");
        String category = (String) payload.getOrDefault("category", "科技");

        List<NewsArticle> articles = crawlerService.crawlFromUrl(url, category);
        for (NewsArticle article : articles) {
            newsService.saveArticle(article);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("url", url);
        response.put("count", articles.size());
        response.put("articles", articles);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/task/comprehensive")
    public ResponseEntity<Map<String, Object>> submitComprehensiveTask(@RequestBody Map<String, Object> payload) {
        String topic = (String) payload.getOrDefault("topic", "AI技术发展");
        Map<String, Object> response = new HashMap<>();

        Workflow workflow = workflowEngine.createStandardNewsWorkflow(topic);
        workflowEngine.executeWorkflow(workflow.getId());

        response.put("workflowId", workflow.getId());
        response.put("topic", topic);
        response.put("message", "全流程任务已启动: 采集→编辑→分析→发布");
        response.put("agents", List.of("Collector-01", "Editor-01", "Analyst-01", "Publisher-01"));
        response.put("status", "PROCESSING");

        return ResponseEntity.ok(response);
    }
}
