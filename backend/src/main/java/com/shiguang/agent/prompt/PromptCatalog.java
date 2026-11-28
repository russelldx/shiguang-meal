package com.shiguang.agent.prompt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 提示词目录：启动时把 {@code classpath:prompts} 下的 Markdown 全部读进内存。
 *
 * <p>键取文件名（去掉扩展名），目录只用于分类。模板用 {@code ${变量}} 占位，
 * 由 {@link #render(String, Map)} 替换；提示词不再写死在业务类里。</p>
 */
@Slf4j
@Component
public class PromptCatalog {

    private static final String LOCATION = "classpath*:prompts/**/*.md";

    private final Map<String, String> prompts = new LinkedHashMap<>();

    public PromptCatalog() {
        this(new PathMatchingResourcePatternResolver());
    }

    PromptCatalog(ResourcePatternResolver resolver) {
        load(resolver);
    }

    public String get(String name) {
        String text = prompts.get(name);
        if (text == null) {
            throw new IllegalStateException("提示词不存在: " + name);
        }
        return text;
    }

    public boolean contains(String name) {
        return prompts.containsKey(name);
    }

    /** 用 ${变量} 占位替换；未提供的占位保持原样，方便排查漏传。 */
    public String render(String name, Map<String, String> variables) {
        String text = get(name);
        if (variables == null || variables.isEmpty()) {
            return text;
        }
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            text = text.replace("${" + entry.getKey() + "}", entry.getValue() == null ? "" : entry.getValue());
        }
        return text;
    }

    private void load(ResourcePatternResolver resolver) {
        try {
            Resource[] resources = resolver.getResources(LOCATION);
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                if (filename == null || !filename.endsWith(".md")) {
                    continue;
                }
                String key = filename.substring(0, filename.length() - 3);
                prompts.put(key, new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            }
            log.info("加载提示词 {} 个: {}", prompts.size(), prompts.keySet());
        } catch (IOException e) {
            throw new IllegalStateException("加载提示词失败", e);
        }
    }
}
