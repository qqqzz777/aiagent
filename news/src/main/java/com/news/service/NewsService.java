package com.news.service;

import com.news.model.NewsArticle;
import com.news.model.AgentTask;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NewsService {

    private final Map<String, NewsArticle> articleStore = new ConcurrentHashMap<>();
    private final Map<String, List<NewsArticle>> categoryIndex = new ConcurrentHashMap<>();

    public NewsArticle saveArticle(NewsArticle article) {
        article.setId(UUID.randomUUID().toString());
        articleStore.put(article.getId(), article);

        for (String category : article.getCategories()) {
            categoryIndex.computeIfAbsent(category, k -> new ArrayList<>()).add(article);
        }

        return article;
    }

    public NewsArticle updateArticle(NewsArticle article) {
        if (articleStore.containsKey(article.getId())) {
            articleStore.put(article.getId(), article);
        }
        return article;
    }

    public Optional<NewsArticle> getArticle(String id) {
        return Optional.ofNullable(articleStore.get(id));
    }

    public List<NewsArticle> getAllArticles() {
        return new ArrayList<>(articleStore.values());
    }

    public List<NewsArticle> getArticlesByCategory(String category) {
        return categoryIndex.getOrDefault(category, List.of());
    }

    public List<NewsArticle> getArticlesByStatus(NewsArticle.ArticleStatus status) {
        return articleStore.values().stream()
                .filter(a -> a.getStatus() == status)
                .toList();
    }

    public List<NewsArticle> searchArticles(String keyword) {
        String lowerKeyword = keyword.toLowerCase();
        return articleStore.values().stream()
                .filter(a -> a.getTitle().toLowerCase().contains(lowerKeyword)
                        || a.getSummary().toLowerCase().contains(lowerKeyword)
                        || a.getTags().stream().anyMatch(t -> t.toLowerCase().contains(lowerKeyword)))
                .toList();
    }

    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalArticles", articleStore.size());
        stats.put("publishedArticles", getArticlesByStatus(NewsArticle.ArticleStatus.PUBLISHED).size());
        stats.put("draftArticles", getArticlesByStatus(NewsArticle.ArticleStatus.DRAFT).size());
        stats.put("averageSentiment", articleStore.values().stream()
                .filter(a -> a.getSentimentScore() != null)
                .mapToDouble(NewsArticle::getSentimentScore)
                .average()
                .orElse(0.0));
        return stats;
    }

    public void deleteArticle(String id) {
        articleStore.remove(id);
    }
}
