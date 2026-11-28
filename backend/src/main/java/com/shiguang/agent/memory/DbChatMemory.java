package com.shiguang.agent.memory;

import com.shiguang.agent.config.AiProperties;
import com.shiguang.domain.entity.ChatMessage;
import com.shiguang.service.ChatContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 基于 sg_chat_message 的聊天记忆，供 Spring AI 的记忆顾问注入历史消息。
 *
 * <p>读取：请求开始时由 {@link #prepare} 按用户设置的字符限额装好近期消息和更早摘要，
 * 同一请求里的 {@link #get} 直接复用，不重复查库。近期消息按角色还原成
 * user/assistant 消息，单条仍按配置截断；更早的摘要由调用方放进系统提示词。</p>
 *
 * <p>写入仍由 ChatService 负责：它保存的是经过安全过滤、去掉选项标记后的最终回答，
 * 与聊天记录页看到的内容一致。因此这里的 {@link #add} 和 {@link #clear} 不落库，
 * 避免模型原始输出或重复消息写进聊天记录。</p>
 */
@Component
@RequiredArgsConstructor
public class DbChatMemory implements ChatMemory {

    private final ChatContextService contextService;
    private final AiProperties aiProperties;

    /** 当前请求已加载的上下文，按会话 id 暂存，请求结束时清掉。 */
    private final ThreadLocal<Map<Long, ChatContextService.Context>> cache = new ThreadLocal<>();

    /**
     * 进入业务前加载一次上下文，返回给调用方拿上下文提示。
     */
    public ChatContextService.Context prepare(long conversationId, Integer limit) {
        ChatContextService.Context context = contextService.build(conversationId, limit);
        Map<Long, ChatContextService.Context> contexts = cache.get();
        if (contexts == null) {
            contexts = new HashMap<>();
            cache.set(contexts);
        }
        contexts.put(conversationId, context);
        return context;
    }

    /** 请求结束时释放暂存，避免线程复用把上一个请求的上下文带进来。 */
    public void release(long conversationId) {
        Map<Long, ChatContextService.Context> contexts = cache.get();
        if (contexts == null) {
            return;
        }
        contexts.remove(conversationId);
        if (contexts.isEmpty()) {
            cache.remove();
        }
    }

    @Override
    public List<Message> get(String conversationId) {
        Long id = parseId(conversationId);
        if (id == null) {
            return List.of();
        }
        Map<Long, ChatContextService.Context> contexts = cache.get();
        ChatContextService.Context context = contexts == null ? null : contexts.get(id);
        if (context == null) {
            context = contextService.build(id, null);
        }
        return messages(context);
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        // 聊天记录由 ChatService 统一写入，见类注释。
    }

    @Override
    public void clear(String conversationId) {
        // 会话过期由 ChatService 按保留天数过滤，这里不需要清理。
    }

    private List<Message> messages(ChatContextService.Context context) {
        int max = aiProperties.getMemory().getMessageChars();
        List<Message> messages = new ArrayList<>();
        for (ChatMessage message : context.getRecentMessages()) {
            String content = oneLine(message.getContent(), max);
            if (!StringUtils.hasText(content)) {
                continue;
            }
            messages.add("user".equals(message.getRole())
                    ? new UserMessage(content) : new AssistantMessage(content));
        }
        return messages;
    }

    private String oneLine(String value, int max) {
        if (value == null) {
            return "";
        }
        String text = value.replace('\n', ' ').trim();
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    private Long parseId(String conversationId) {
        try {
            return Long.valueOf(conversationId);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
