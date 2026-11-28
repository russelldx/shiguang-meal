package com.shiguang.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 业务参数：限流、候选数、场景化模型参数与记忆预算。
 *
 * <p>连接与模型名仍由 {@code spring.ai.*} 管理，这里只放业务侧会调整的值，
 * 让“改一个参数”只需要动一个地方。</p>
 */
@Data
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    /** 总开关；关闭后所有 AI 能力走规则降级。 */
    private boolean enabled = true;

    /** 对外展示的模型名称，换模型时只改配置。 */
    private String providerName = "DeepSeek";

    /** 每个用户每分钟最多调用次数。 */
    private int rateLimitPerMinute = 20;

    /** 推荐时交给模型的候选菜品上限。 */
    private int maxCandidates = 40;

    private Memory memory = new Memory();

    /** 聊天上下文预算，单位是字符。 */
    @Data
    public static class Memory {
        private int defaultLimit = 400_000;
        private int minLimit = 1_000;
        private int maxLimit = 400_000;
        private int injectLimit = 100_000;
        private int loadLimit = 2_000;
        private int minRecent = 2;
        private int messageChars = 500;
        private int briefLines = 8;
        private int briefLineChars = 40;
        private double recentShare = 0.7;
    }
}
