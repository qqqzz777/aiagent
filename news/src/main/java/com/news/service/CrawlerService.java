package com.news.service;

import com.news.model.NewsArticle;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CrawlerService {

    public List<NewsArticle> crawlFromUrl(String url, String category) {
        List<NewsArticle> articles = new ArrayList<>();
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(10000)
                    .get();

            Elements articleElements = doc.select("article, .article, .post, .news-item, .story");
            if (articleElements.isEmpty()) {
                articleElements = doc.select("a[href*='news'], a[href*='article'], a[href*='post']");
            }

            int count = 0;
            for (Element element : articleElements) {
                if (count >= 10) break;

                String title = extractTitle(element);
                String link = extractLink(element, url);
                String summary = extractSummary(element);

                if (title == null || title.isBlank()) continue;

                NewsArticle article = new NewsArticle();
                article.setTitle(title);
                article.setSourceUrl(link);
                article.setSource(url);
                article.setSummary(summary != null ? summary : "");
                article.setContent("");
                article.getCategories().add(category);
                article.setStatus(NewsArticle.ArticleStatus.DRAFT);
                article.setPriority(5);
                articles.add(article);
                count++;
            }

        } catch (Exception e) {
            System.err.println("爬取失败: " + url + " - " + e.getMessage());
        }
        return articles;
    }

    private String extractTitle(Element element) {
        Element titleEl = element.selectFirst("h1, h2, h3, h4, .title, .headline");
        if (titleEl != null) {
            return titleEl.text().trim();
        }
        String text = element.text().trim();
        if (text.length() > 100) {
            text = text.substring(0, 100) + "...";
        }
        return text.isEmpty() ? null : text;
    }

    private String extractLink(Element element, String baseUrl) {
        Element linkEl = element.selectFirst("a[href]");
        if (linkEl == null && element.tagName().equals("a")) {
            linkEl = element;
        }
        if (linkEl != null) {
            String href = linkEl.attr("abs:href");
            if (href.isEmpty()) {
                href = linkEl.attr("href");
                if (!href.startsWith("http")) {
                    try {
                        java.net.URI uri = new java.net.URI(baseUrl);
                        href = uri.resolve(href).toString();
                    } catch (Exception e) {
                        href = baseUrl;
                    }
                }
            }
            return href;
        }
        return baseUrl;
    }

    private String extractSummary(Element element) {
        Element summaryEl = element.selectFirst("p, .summary, .excerpt, .description, .snippet");
        if (summaryEl != null) {
            String text = summaryEl.text().trim();
            return text.length() > 200 ? text.substring(0, 200) + "..." : text;
        }
        return null;
    }
}
