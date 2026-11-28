package com.shiguang.agent.llm;

import com.shiguang.agent.config.AiProperties;
import com.shiguang.agent.limit.AiRateLimit;
import com.shiguang.common.BizException;
import com.shiguang.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.ToolCallAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 大模型调用入口：封装 ChatClient、工具循环与降级判断。
 *
 * <p>连接、模型名与采样参数由 {@code spring.ai.*} 管理，这里只负责业务侧的使用方式：
 * 普通问答直接调用；需要查数据时把工具回调和调用预算交给 Spring AI 的
 * {@link ToolCallAdvisor}，由框架完成工具调用与多轮回填，不再自己解析模型输出。</p>
 *
 * <p>按用户限流由 {@code AiRateLimitAspect} 在切面里完成，多实例共享额度；
 * 模型不可用时由调用方走规则降级。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiClient {

    /** 记忆顾问排在工具顾问外层，一次请求只取一次历史、只写一次消息。 */
    private static final int MEMORY_ADVISOR_ORDER = Ordered.HIGHEST_PRECEDENCE + 200;

    private final ObjectProvider<ChatClient.Builder> builderProvider;
    private final AiProperties properties;
    private final ToolCallingManager toolCallingManager;
    private final ChatMemory chatMemory;

    private volatile ChatClient client;
    private volatile ToolCallAdvisor toolCallAdvisor;
    private volatile MessageChatMemoryAdvisor memoryAdvisor;

    public boolean available() {
        if (!properties.isEnabled()) {
            return false;
        }
        return client() != null;
    }

    /**
     * 发起一次对话。系统提示词由路由配置或业务模板注入。
     *
     * @throws BizException 429 当用户超过每分钟调用额度
     */
    @AiRateLimit
    public String ask(long userId, String system, String user) {
        ChatClient chatClient = requireClient();
        try {
            String content = chatClient.prompt()
                    .system(system)
                    .user(user)
                    .call()
                    .content();
            return requireContent(content);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("调用大模型失败: {}", e.getMessage());
            throw new BizException(ErrorCode.BAD_GATEWAY, "助手开小差了，稍后再试");
        }
    }

    /**
     * 带工具的对话：模型需要数据时由框架执行工具并回填结果，直到给出中文回答。
     *
     * @param tools          本次请求允许使用的工具，已按用户权限过滤
     * @param toolContext    用户、原话与调用预算，工具通过 {@code ToolContext} 读取
     * @param conversationId 会话 id；不为空时由记忆顾问带上历史消息
     */
    @AiRateLimit
    public String ask(long userId, String system, String user,
                      List<ToolCallback> tools, Map<String, Object> toolContext,
                      Long conversationId) {
        if (tools == null || tools.isEmpty()) {
            return ask(userId, system, user);
        }
        ChatClient chatClient = requireClient();
        try {
            var spec = chatClient.prompt()
                    .system(system)
                    .user(user)
                    .toolCallbacks(tools)
                    .toolContext(toolContext);
            if (conversationId == null) {
                spec = spec.advisors(advisor());
            } else {
                spec = spec.advisors(advisors -> advisors
                        .advisors(memoryAdvisor(), advisor())
                        .param(ChatMemory.CONVERSATION_ID, String.valueOf(conversationId)));
            }
            String content = spec.call().content();
            return requireContent(content);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("带工具的模型调用失败: {}", e.getMessage());
            throw new BizException(ErrorCode.BAD_GATEWAY, "助手开小差了，稍后再试");
        }
    }

    /**
     * 结构化输出：让模型按给定类型返回对象。
     *
     * <p>格式说明由 Spring AI 追加到用户消息，返回的 JSON 直接转成对象，
     * 业务层不用自己截取 JSON 文本。</p>
     */
    @AiRateLimit
    public <T> T askEntity(long userId, String system, String user, Class<T> type) {
        ChatClient chatClient = requireClient();
        try {
            T entity = chatClient.prompt()
                    .system(system)
                    .user(user)
                    .call()
                    .entity(type);
            if (entity == null) {
                throw new BizException(ErrorCode.BAD_GATEWAY, "助手没有返回内容");
            }
            return entity;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("结构化模型调用失败: {}", e.getMessage());
            throw new BizException(ErrorCode.BAD_GATEWAY, "助手开小差了，稍后再试");
        }
    }

    private String requireContent(String content) {
        if (!StringUtils.hasText(content)) {
            throw new BizException(ErrorCode.BAD_GATEWAY, "助手没有返回内容");
        }
        return content.trim();
    }

    private ChatClient requireClient() {
        ChatClient chatClient = client();
        if (chatClient == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "智能助手暂不可用");
        }
        return chatClient;
    }

    private ChatClient client() {
        if (client != null) {
            return client;
        }
        synchronized (this) {
            if (client == null) {
                ChatClient.Builder builder = builderProvider.getIfAvailable();
                if (builder == null) {
                    log.warn("未检测到 ChatClient，AI 功能将走规则降级");
                    return null;
                }
                client = builder.build();
            }
        }
        return client;
    }

    private ToolCallAdvisor advisor() {
        ToolCallAdvisor advisor = toolCallAdvisor;
        if (advisor == null) {
            synchronized (this) {
                if (toolCallAdvisor == null) {
                    toolCallAdvisor = ToolCallAdvisor.builder()
                            .toolCallingManager(toolCallingManager)
                            .build();
                }
                advisor = toolCallAdvisor;
            }
        }
        return advisor;
    }

    private MessageChatMemoryAdvisor memoryAdvisor() {
        MessageChatMemoryAdvisor advisor = memoryAdvisor;
        if (advisor == null) {
            synchronized (this) {
                if (memoryAdvisor == null) {
                    memoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory)
                            .order(MEMORY_ADVISOR_ORDER)
                            .build();
                }
                advisor = memoryAdvisor;
            }
        }
        return advisor;
    }
}
