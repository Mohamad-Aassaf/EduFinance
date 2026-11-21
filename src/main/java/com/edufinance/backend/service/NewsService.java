package com.edufinance.backend.service;

import com.kwabenaberko.newsapilib.NewsApiClient;
import com.kwabenaberko.newsapilib.models.request.EverythingRequest;
import com.kwabenaberko.newsapilib.models.request.TopHeadlinesRequest;
import com.kwabenaberko.newsapilib.models.request.SourcesRequest;
import com.kwabenaberko.newsapilib.models.response.ArticleResponse;
import com.kwabenaberko.newsapilib.models.response.SourcesResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
public class NewsService {

    // Plano gratuito da NewsAPI: 100 requisições por dia
    private static final long CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(15);

    private record CacheEntry(ArticleResponse response, long criadoEm) {
    }

    private final NewsApiClient newsApiClient;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public NewsService(@Value("${news.api.key:}") String apiKey) {
        this.newsApiClient = new NewsApiClient(apiKey);
    }

    public ArticleResponse buscarNoticias(String query, String language) {
        String chave = language + "|" + query.trim().toLowerCase();
        CacheEntry salvo = cache.get(chave);
        if (salvo != null && System.currentTimeMillis() - salvo.criadoEm() < CACHE_TTL_MS) {
            return salvo.response();
        }
        ArticleResponse response = getEverything(query, language).orTimeout(20, TimeUnit.SECONDS).join();
        if (response.getArticles() != null) {
            response.getArticles().removeIf(a -> !ehFonteBrasileira(a.getUrl()));
        }
        cache.put(chave, new CacheEntry(response, System.currentTimeMillis()));
        return response;
    }

    // "pt" também traz Portugal; a seção é sobre a economia brasileira
    private static boolean ehFonteBrasileira(String url) {
        if (url == null) return false;
        try {
            String host = java.net.URI.create(url).getHost();
            if (host == null) return false;
            host = host.toLowerCase();
            return !host.endsWith(".pt") && !host.endsWith("noticiasaominuto.com") && !host.endsWith(".ao");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public CompletableFuture<ArticleResponse> getEverything(String query, String language) {
        CompletableFuture<ArticleResponse> future = new CompletableFuture<>();
        newsApiClient.getEverything(
                new EverythingRequest.Builder()
                        .q(query)
                        .language(language)
                        .sortBy("publishedAt")
                        .pageSize(30)
                        .build(),
                new NewsApiClient.ArticlesResponseCallback() {
                    @Override
                    public void onSuccess(ArticleResponse response) {
                        future.complete(response);
                    }

                    @Override
                    public void onFailure(Throwable throwable) {
                        future.completeExceptionally(throwable);
                    }
                });
        return future;
    }

    public CompletableFuture<ArticleResponse> getTopHeadlines(String query, String language) {
        CompletableFuture<ArticleResponse> future = new CompletableFuture<>();
        newsApiClient.getTopHeadlines(
                new TopHeadlinesRequest.Builder()
                        .q(query)
                        .language(language)
                        .build(),
                new NewsApiClient.ArticlesResponseCallback() {
                    @Override
                    public void onSuccess(ArticleResponse response) {
                        future.complete(response);
                    }

                    @Override
                    public void onFailure(Throwable throwable) {
                        future.completeExceptionally(throwable);
                    }
                });
        return future;
    }

    public CompletableFuture<SourcesResponse> getSources(String language, String country) {
        CompletableFuture<SourcesResponse> future = new CompletableFuture<>();
        newsApiClient.getSources(
                new SourcesRequest.Builder()
                        .language(language)
                        .country(country)
                        .build(),
                new NewsApiClient.SourcesCallback() {
                    @Override
                    public void onSuccess(SourcesResponse response) {
                        future.complete(response);
                    }

                    @Override
                    public void onFailure(Throwable throwable) {
                        future.completeExceptionally(throwable);
                    }
                });
        return future;
    }
}
