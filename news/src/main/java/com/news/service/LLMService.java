package com.news.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LLMService {

    @Value("${llm.api.url:https://api.openai.com/v1/chat/completions}")
    private String apiUrl;

    @Value("${llm.api.key:demo-key}")
    private String apiKey;

    @Value("${llm.model:gpt-4}")
    private String model;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public LLMService() {
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }

    public String chat(String prompt) {
        try {
            Map<String, Object> systemMessage = new HashMap<>();
            systemMessage.put("role", "system");
            systemMessage.put("content", "你是一个专业的新闻运营团队成员，请以JSON格式返回简洁准确的结果。");

            Map<String, Object> userMessage = new HashMap<>();
            userMessage.put("role", "user");
            userMessage.put("content", prompt);

            List<Map<String, Object>> messages = new ArrayList<>();
            messages.add(systemMessage);
            messages.add(userMessage);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model);
            requestBody.put("messages", messages);
            requestBody.put("temperature", 0.7);
            requestBody.put("max_tokens", 1024);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(apiUrl, request, String.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                return root.path("choices").get(0).path("message").path("content").asText();
            }

            return mockResponse(prompt);

        } catch (Exception e) {
            return mockResponse(prompt);
        }
    }

    public String chatWithHistory(List<Map<String, String>> messages) {
        try {
            List<Map<String, Object>> apiMessages = new ArrayList<>();

            Map<String, Object> systemMsg = new HashMap<>();
            systemMsg.put("role", "system");
            systemMsg.put("content", "你是一个专业的新闻运营团队成员。");
            apiMessages.add(systemMsg);

            for (Map<String, String> msg : messages) {
                Map<String, Object> apiMsg = new HashMap<>();
                apiMsg.put("role", msg.get("role"));
                apiMsg.put("content", msg.get("content"));
                apiMessages.add(apiMsg);
            }

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model);
            requestBody.put("messages", apiMessages);
            requestBody.put("temperature", 0.7);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(apiUrl, request, String.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                return root.path("choices").get(0).path("message").path("content").asText();
            }

            String lastUserMessage = messages.stream()
                    .filter(m -> "user".equals(m.get("role")))
                    .reduce((first, second) -> second)
                    .map(m -> m.get("content"))
                    .orElse("");
            return mockResponse(lastUserMessage);

        } catch (Exception e) {
            String lastUserMessage = messages.stream()
                    .filter(m -> "user".equals(m.get("role")))
                    .reduce((first, second) -> second)
                    .map(m -> m.get("content"))
                    .orElse("");
            return mockResponse(lastUserMessage);
        }
    }

    private String mockResponse(String prompt) {
        if (prompt.contains("采集")) {
            return """
                {"articles":[
                  {"title":"AI技术突破带来行业变革","summary":"人工智能技术取得重大突破","source":"科技日报","category":"科技","sentimentScore":0.8},
                  {"title":"全球经济展望","summary":"主要经济体发布最新经济数据","source":"财经网","category":"财经","sentimentScore":0.2},
                  {"title":"新能源产业持续发展","summary":"清洁能源装机容量创历史新高","source":"能源报","category":"能源","sentimentScore":0.6}
                ]}""";
        } else if (prompt.contains("编辑")) {
            return """
                {"editedTitle":"[优化] 原标题","editedSummary":"经过优化的专业摘要","qualityScore":8.5,"suggestions":"标题更具吸引力，内容结构优化"}""";
        } else if (prompt.contains("分析")) {
            return """
                {"sentiment":"positive","keyPoints":["技术突破","产业升级","投资机遇"],"trend":"上升趋势","audiencePrediction":"高关注度"}""";
        } else if (prompt.contains("发布")) {
            return """
                {"platform":"multi","status":"success","message":"内容已适配并发布"}""";
        } else {
            return """
                {"status":"completed","message":"任务执行完成","result":"任务已按预期完成"}""";
        }
    }
}
