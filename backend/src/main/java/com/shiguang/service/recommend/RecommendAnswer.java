package com.shiguang.service.recommend;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 模型推荐的结构化输出：字段与 {@code prompts/recommend-system.md} 里的约定一致，
 * 由 Spring AI 的实体转换直接映射，业务层不再手工截取 JSON。
 */
@Data
public class RecommendAnswer {

    /** 一句话总述，通常先点明命中的规则。 */
    private String summary;

    private List<Pick> picks = new ArrayList<>();

    @Data
    public static class Pick {
        private Long foodId;
        private String reason;
    }
}
