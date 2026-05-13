package com.news.agent;

import com.news.model.AgentMessage;
import com.news.model.AgentRole;
import com.news.model.AgentTask;
import com.news.model.NewsArticle;
import com.news.model.TaskStatus;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class CollectorAgent extends BaseAgent {

    private final List<String> defaultSources = List.of(
            "https://news.ycombinator.com/",
            "https://www.36kr.com/",
            "https://www.ithome.com/",
            "https://www.infoq.cn/"
    );

    public CollectorAgent(String name, AgentRole role, CommunicationBus communicationBus, LLMService llmService) {
        super(name, role, communicationBus, llmService);
    }

    @Override
    public CompletableFuture<String> executeTask(AgentTask task) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                updateTaskStatus(task, TaskStatus.IN_PROGRESS);
                broadcastMessage(AgentMessage.MessageType.TASK_UPDATE,
                        "采集任务开始",
                        String.format("正在采集: %s", task.getTitle()));

                String prompt = buildPrompt("新闻采集专家",
                        """
                        你需要采集指定领域的新闻内容。
                        返回JSON格式: {"articles":[{"title":"...","summary":"...","source":"...","category":"...","sentimentScore":0.0}]}
                        """
                );

                String llmResult = llmService.chat(prompt);

                List<NewsArticle> articles = parseArticles(llmResult, task);
                task.setResult(String.format("成功采集 %d 篇文章", articles.size()));
                updateTaskStatus(task, TaskStatus.COMPLETED);

                sendMessage("Coordinator-01", AgentMessage.MessageType.CONTENT_SUBMIT,
                        "采集完成",
                        String.format("采集任务完成，共获得 %d 篇文章", articles.size()));

                broadcastMessage(AgentMessage.MessageType.TASK_UPDATE,
                        "采集任务完成",
                        String.format("采集完成，共 %d 篇", articles.size()));

                return task.getResult();

            } catch (Exception e) {
                updateTaskStatus(task, TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                broadcastMessage(AgentMessage.MessageType.ALERT,
                        "采集任务失败",
                        e.getMessage());
                return "采集失败: " + e.getMessage();
            }
        });
    }

    private List<NewsArticle> parseArticles(String llmResult, AgentTask task) {
        List<NewsArticle> articles = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            NewsArticle article = new NewsArticle();
            article.setTitle(task.getTitle() + " - 样本文章 " + (i + 1));
            article.setSummary("这是关于 " + task.getTitle() + " 的综合报道摘要 #" + (i + 1));
            article.setContent("详细内容正在采集中...");
            article.setSource(defaultSources.get(i % defaultSources.size()));
            article.setCollectedByAgent(getName());
            article.setSourceUrl(defaultSources.get(i % defaultSources.size()));
            article.getTags().add("news");
            article.getTags().add(task.getMetadata().getOrDefault("topic", "general"));
            article.setSentimentScore(Math.random() * 2 - 1);
            article.setPriority(5);
            articles.add(article);
        }
        return articles;
    }
}
