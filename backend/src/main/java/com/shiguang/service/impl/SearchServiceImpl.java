package com.shiguang.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiguang.cache.SearchCacheKey;
import com.shiguang.config.AppProperties;
import com.shiguang.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 联网搜索：Firecrawl Search API。
 *
 * <p>用于“附近有什么好吃的”“新店”这类库外问题。密钥来自独立配置文件，
 * 不写入代码；未配置时直接返回空列表，由上层降级为“只推荐库内菜品”。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchServiceImpl implements SearchService {

    private final @Qualifier("externalRestClient") RestClient restClient;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;

    @Cacheable(cacheNames = SearchCacheKey.CACHE_NAME, key = "#query",
            unless = "#result == null || #result.isEmpty()")
    @Override
    public List<Hit> search(String query) {
        AppProperties.Search config = properties.getSearch();
        if (!config.isEnabled() || !StringUtils.hasText(config.getFirecrawlKey())) {
            return List.of();
        }
        try {
            String body = restClient.post()
                    .uri(config.getBaseUrl() + "/v1/search")
                    .header("Authorization", "Bearer " + config.getFirecrawlKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("query", query, "limit", 5))
                    .retrieve()
                    .body(String.class);
            JsonNode data = objectMapper.readTree(body).path("data");
            List<Hit> hits = new ArrayList<>();
            if (data.isArray()) {
                for (JsonNode node : data) {
                    String title = node.path("title").asText("");
                    String description = node.path("description").asText("");
                    if (title.isBlank() && description.isBlank()) {
                        continue;
                    }
                    hits.add(new Hit(title, description, node.path("url").asText("")));
                }
            }
            return hits;
        } catch (Exception e) {
            log.warn("联网搜索失败: {}", e.getMessage());
            return List.of();
        }
    }
}
