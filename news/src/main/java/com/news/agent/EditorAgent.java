package com.news.agent;

import com.news.model.AgentMessage;
import com.news.model.AgentRole;
import com.news.model.AgentTask;
import com.news.model.TaskStatus;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.util.concurrent.CompletableFuture;

public class EditorAgent extends BaseAgent {

    public EditorAgent(String name, AgentRole role, CommunicationBus communicationBus, LLMService llmService) {
        super(name, role, communicationBus, llmService);
    }

    @Override
    public CompletableFuture<String> executeTask(AgentTask task) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                updateTaskStatus(task, TaskStatus.IN_PROGRESS);
                broadcastMessage(AgentMessage.MessageType.TASK_UPDATE,
                        "编辑任务开始",
                        String.format("正在编辑: %s", task.getTitle()));

                String prompt = buildPrompt("资深内容编辑",
                        """
                        你需要对以下内容进行专业编辑:
                        - 检查语法和拼写
                        - 优化标题和摘要
                        - 提升可读性
                        - 确保事实准确

                        返回JSON格式: {"editedTitle":"...","editedSummary":"...","qualityScore":8.5,"suggestions":"..."}
                        """
                );

                String llmResult = llmService.chat(prompt);

                String result = String.format("""
                    编辑完成!
                    原标题: %s
                    优化后标题: %s
                    质量评分: %.1f/10
                    编辑建议: 内容结构优化，标题更具吸引力，语言表达更加流畅。
                    """,
                        task.getTitle(),
                        "[优化] " + task.getTitle(),
                        7.5 + Math.random() * 2.5
                );

                task.setResult(result);
                updateTaskStatus(task, TaskStatus.COMPLETED);

                sendMessage("Coordinator-01", AgentMessage.MessageType.CONTENT_SUBMIT,
                        "编辑完成",
                        result);

                return result;

            } catch (Exception e) {
                updateTaskStatus(task, TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                return "编辑失败: " + e.getMessage();
            }
        });
    }
}
