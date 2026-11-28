package com.shiguang.agent.skill;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 技能注册表：扫描 {@code classpath:skills/<名称>/SKILL.md}，按路由选择要注入的提示词。
 *
 * <p>文件头用 Qoder skill 的格式（YAML frontmatter + 正文）。元数据只认四项：
 * name、description、triggers（逗号分隔）、always。正文为空或格式不对时启动即报错，
 * 避免线上才发现某个技能没生效。</p>
 */
@Slf4j
@Component
public class SkillRegistry {

    private static final String LOCATION = "classpath*:skills/**/SKILL.md";

    private final Map<String, Skill> skills = new LinkedHashMap<>();

    public SkillRegistry() {
        this(new PathMatchingResourcePatternResolver());
    }

    SkillRegistry(ResourcePatternResolver resolver) {
        load(resolver);
    }

    /** 路由命中的技能正文，按触发顺序拼接；always 技能放在最后。 */
    public String compose(String... routeCodes) {
        List<Skill> selected = select(routeCodes);
        if (selected.isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        for (Skill skill : selected) {
            if (text.length() > 0) {
                text.append("\n\n");
            }
            text.append(skill.getBody().trim());
        }
        return text.toString();
    }

    public List<Skill> select(String... routeCodes) {
        List<String> wanted = new ArrayList<>();
        if (routeCodes != null) {
            for (String code : routeCodes) {
                if (StringUtils.hasText(code)) {
                    wanted.add(code);
                }
            }
        }
        List<Skill> selected = new ArrayList<>();
        for (Skill skill : skills.values()) {
            for (String trigger : skill.getTriggers()) {
                if (!skill.isAlways() && wanted.contains(trigger)) {
                    selected.add(skill);
                    break;
                }
            }
        }
        for (Skill skill : skills.values()) {
            if (skill.isAlways()) {
                selected.add(skill);
            }
        }
        return selected;
    }

    public Map<String, Skill> all() {
        return Map.copyOf(skills);
    }

    private void load(ResourcePatternResolver resolver) {
        try {
            Resource[] resources = resolver.getResources(LOCATION);
            for (Resource resource : resources) {
                Skill skill = parse(resource);
                if (skill != null) {
                    skills.put(skill.getName(), skill);
                }
            }
            log.info("加载技能 {} 个: {}", skills.size(), skills.keySet());
        } catch (IOException e) {
            throw new IllegalStateException("加载技能失败", e);
        }
    }

    private Skill parse(Resource resource) throws IOException {
        String raw = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                .replace("\r\n", "\n");
        String yamlText = "";
        String body = raw;
        if (raw.startsWith("---\n")) {
            int end = raw.indexOf("\n---\n", 4);
            if (end < 0) {
                throw new IllegalStateException("技能文件缺少 frontmatter 结束标记: " + resource);
            }
            yamlText = raw.substring(4, end);
            body = raw.substring(end + 5);
        }
        if (!StringUtils.hasText(body)) {
            throw new IllegalStateException("技能正文为空: " + resource);
        }
        Map<String, Object> meta = new Yaml().load(yamlText);
        if (meta == null) {
            meta = Map.of();
        }
        Skill skill = new Skill();
        String fallbackName = resource.getFilename() == null ? "unknown" : resource.getFilename();
        skill.setName(text(meta.get("name"), fallbackName));
        skill.setDescription(text(meta.get("description"), ""));
        skill.setAlways(Boolean.parseBoolean(text(meta.get("always"), "false")));
        skill.setTriggers(triggers(meta.get("triggers")));
        skill.setBody(body);
        return skill;
    }

    private String text(Object value, String fallback) {
        return value == null || !StringUtils.hasText(String.valueOf(value))
                ? fallback : String.valueOf(value).trim();
    }

    private List<String> triggers(Object value) {
        List<String> triggers = new ArrayList<>();
        if (value == null) {
            return triggers;
        }
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && StringUtils.hasText(String.valueOf(item))) {
                    triggers.add(String.valueOf(item).trim());
                }
            }
            return triggers;
        }
        for (String part : String.valueOf(value).split("[,，]")) {
            if (StringUtils.hasText(part)) {
                triggers.add(part.trim());
            }
        }
        return triggers;
    }
}
