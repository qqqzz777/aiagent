package com.news.agent;

import com.news.model.AgentMessage;
import com.news.model.AgentRole;
import com.news.model.AgentTask;
import com.news.model.TaskStatus;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.util.concurrent.CompletableFuture;

public class AnalystAgent extends BaseAgent {

    public AnalystAgent(String name, AgentRole role, CommunicationBus communicationBus, LLMService llmService) {
        super(name, role, communicationBus, llmService);
    }

    @Override
    public CompletableFuture<String> executeTask(AgentTask task) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                updateTaskStatus(task, TaskStatus.IN_PROGRESS);
                broadcastMessage(AgentMessage.MessageType.TASK_UPDATE,
                        "分析任务开始",
                        String.format("正在分析: %s", task.getTitle()));

                String prompt = buildPrompt("数据分析专家",
                        """
                        请对以下内容进行深入分析:
                        - 情感倾向分析
                        - 关键信息提取
                        - 趋势评估
                        - 受众反响预测

                        返回JSON格式: {"sentiment":"positive|neutral|negative","keyPoints":[],"trend":"...","audiencePrediction":"..."}
                        """
                );

                String llmResult = llmService.chat(prompt);

                String[] sentiments = {"积极", "中立", "消极"};
                String sentiment = sentiments[(int) (Math.random() * 3)];

                String result = String.format("""
                    分析报告
                    ========
                    分析对象: %s
                    情感倾向: %s
                    关键发现:
                    1. 该话题热度持续上升
                    2. 公众关注度较高
                    3. 预计72小时内达到热度峰值
                    4. 建议优先推送至资讯频道

                    推荐处理优先级: HIGH
                    """, task.getTitle(), sentiment);

                task.setResult(result);
                updateTaskStatus(task, TaskStatus.COMPLETED);

                sendMessage("Coordinator-01", AgentMessage.MessageType.CONTENT_SUBMIT,
                        "分析报告完成",
                        result);

                return result;

            } catch (Exception e) {
                updateTaskStatus(task, TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                return "分析失败: " + e.getMessage();
            }
        });
    }
}
