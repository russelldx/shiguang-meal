package com.shiguang.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Agent 运行参数：会话保留、工具调用预算与围栏资源。
 */
@Data
@ConfigurationProperties(prefix = "app.agent")
public class AgentProperties {

    /** 历史会话保留天数，超过后不再续聊。 */
    private int conversationKeepDays = 30;

    /** 历史会话列表最多返回条数。 */
    private int conversationListLimit = 50;

    /** 单轮最多执行多少次工具调用，超过后由模型收尾。 */
    private int maxToolCalls = 6;

    /** 敏感词表位置，支持 classpath: 与文件路径。 */
    private String sensitiveWordsPath = "classpath:guard/sensitive-words.txt";

    /** 单条记录写库前允许的最大字符数，避免超长内容入库。 */
    private int maxWriteTextChars = 200;
}
