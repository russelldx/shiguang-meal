package com.shiguang.agent.guard;

import com.shiguang.agent.config.AgentProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 敏感词判定：命中后消息不发送给模型、不写入聊天记录，也不允许通过工具写进数据库。
 *
 * <p>词表由 {@code app.agent.sensitive-words-path} 指定，每行一个片段，忽略空行与注释；
 * 另外按规则识别手机号与 16～19 位长数字（银行卡、身份证等），避免只靠词表漏掉裸号码。
 * 词表缺失时按空清单处理并打日志，不影响启动。</p>
 */
@Slf4j
@Component
public class SensitiveWords {

    private static final Pattern MOBILE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern LONG_NUMBER = Pattern.compile("(?<!\\d)\\d{16,19}(?!\\d)");

    private final List<String> words;

    @Autowired
    public SensitiveWords(AgentProperties properties) {
        this(load(properties.getSensitiveWordsPath()));
    }

    SensitiveWords(List<String> words) {
        this.words = words.stream().map(word -> word.toLowerCase(Locale.ROOT)).toList();
        log.info("加载敏感词 {} 个", this.words.size());
    }

    public boolean contains(String text) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        for (String word : words) {
            if (normalized.contains(word)) {
                return true;
            }
        }
        return MOBILE.matcher(normalized).find() || LONG_NUMBER.matcher(normalized).find();
    }

    private static List<String> load(String path) {
        Resource resource = new DefaultResourceLoader().getResource(path);
        if (!resource.exists()) {
            log.warn("敏感词文件不存在: {}，按空清单处理", path);
            return List.of();
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                resource.getInputStream(), StandardCharsets.UTF_8))) {
            List<String> words = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim();
                if (!word.isEmpty() && !word.startsWith("#")) {
                    words.add(word);
                }
            }
            return words;
        } catch (IOException e) {
            throw new IllegalStateException("读取敏感词文件失败: " + path, e);
        }
    }
}
