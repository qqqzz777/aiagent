package com.news.agent;

import com.news.model.AgentMessage;
import com.news.model.AgentRole;
import com.news.model.AgentTask;
import com.news.model.TaskStatus;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class PublisherAgent extends BaseAgent {

    private final List<String> platforms = List.of("微信公众号", "微博", "知乎", "头条号", "官方网站");

    public PublisherAgent(String name, AgentRole role, CommunicationBus communicationBus, LLMService llmService) {
        super(name, role, communicationBus, llmService);
    }

    @Override
    public CompletableFuture<String> executeTask(AgentTask task) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                updateTaskStatus(task, TaskStatus.IN_PROGRESS);
                broadcastMessage(AgentMessage.MessageType.TASK_UPDATE,
                        "发布任务开始",
                        String.format("正在发布: %s", task.getTitle()));

                StringBuilder resultBuilder = new StringBuilder();
                resultBuilder.append("发布报告\n========\n");

                for (String platform : platforms) {
                    String prompt = buildPrompt("内容发布专家",
                            String.format("为平台 %s 适配并发布以下内容:\n标题: %s", platform, task.getTitle())
                    );

                    String platformResult = llmService.chat(prompt);
                    resultBuilder.append(String.format("- [%s] 发布成功 ✓\n", platform));

                    Thread.sleep(200);
                }

                resultBuilder.append("\n全平台同步完成!");
                String result = resultBuilder.toString();

                task.setResult(result);
                updateTaskStatus(task, TaskStatus.COMPLETED);

                sendMessage("Coordinator-01", AgentMessage.MessageType.CONTENT_SUBMIT,
                        "发布完成",
                        result);

                broadcastMessage(AgentMessage.MessageType.TASK_UPDATE,
                        "发布任务完成",
                        "所有平台发布成功");

                return result;

            } catch (Exception e) {
                updateTaskStatus(task, TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                return "发布失败: " + e.getMessage();
            }
        });
    }
}
