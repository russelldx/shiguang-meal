package com.shiguang.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.agent.config.AiProperties;
import com.shiguang.domain.entity.ChatMessage;
import com.shiguang.mapper.ChatMessageMapper;
import com.shiguang.service.ChatContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 聊天上下文：按用户设置的限额保留近期原文，更早的内容压缩成要点。
 *
 * <p>限额由用户在“我的 → 偏好设置”里调整，默认 40 万字，允许 1000～400000 字。
 * 近期窗口拿约七成预算，从最新消息往前装；窗口之外的消息不会整篇回放，
 * 而是压成“共多少条 + 最早与最近几条要点”。单次注入另外有 10 万字的模型安全线，
 * 用户把限额调得比这更大时，按安全线压缩并给出提示。预算参数在
 * {@code app.ai.memory} 下调整。</p>
 */
@Service
@RequiredArgsConstructor
public class ChatContextServiceImpl implements ChatContextService {

    private final ChatMessageMapper messageMapper;
    private final AiProperties aiProperties;

    @Override
    public Context build(long conversationId) {
        return build(conversationId, null);
    }

    @Override
    public Context build(long conversationId, Integer rawLimit) {
        AiProperties.Memory memory = aiProperties.getMemory();
        int limit = normalizeLimit(rawLimit);
        int budget = Math.min(limit, memory.getInjectLimit());
        long total = messageMapper.selectCount(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getConversationId, conversationId));
        if (total == 0) {
            return new Context("", "", List.of(), 0, limit, memory.getInjectLimit(),
                    0, 0, false);
        }
        List<ChatMessage> loaded = messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getConversationId, conversationId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + memory.getLoadLimit()));
        if (loaded == null || loaded.isEmpty()) {
            return new Context("", "", List.of(), (int) total, limit, memory.getInjectLimit(),
                    0, 0, false);
        }
        loaded = new ArrayList<>(loaded);
        Collections.reverse(loaded);

        int recentBudget = Math.max(200, (int) (budget * memory.getRecentShare()));
        List<String> recentLines = new ArrayList<>();
        List<ChatMessage> recentMessages = new ArrayList<>();
        int used = 0;
        for (int i = loaded.size() - 1; i >= 0; i--) {
            String line = line(loaded.get(i), memory.getMessageChars());
            int cost = line.length() + 1;
            if (recentLines.size() >= memory.getMinRecent() && used + cost > recentBudget) {
                break;
            }
            recentLines.add(0, line);
            recentMessages.add(0, loaded.get(i));
            used += cost;
        }

        int omitted = (int) Math.max(0, total - recentLines.size());
        String brief = "";
        if (omitted > 0) {
            List<ChatMessage> older = loaded.subList(0, loaded.size() - recentLines.size());
            int briefBudget = Math.max(0, budget - used - 24);
            brief = compress(older, omitted, briefBudget);
        }

        String recentText = String.join("\n", recentLines);
        if (omitted > 0 && !recentText.isEmpty()) {
            recentText = "（更早的消息已压缩）\n" + recentText;
        }
        return new Context(recentText, brief, recentMessages, (int) total, limit,
                memory.getInjectLimit(), recentText.length() + brief.length(), omitted, omitted > 0);
    }

    /** 把超出窗口的早期消息压成一句要点：条数、最早两条、最近几条。 */
    private String compress(List<ChatMessage> older, int omitted, int budget) {
        if (budget <= 0) {
            return "";
        }
        AiProperties.Memory memory = aiProperties.getMemory();
        String header = "此前共 " + omitted + " 条消息已压缩";
        if (budget <= header.length()) {
            return trimFromEnd(header, budget);
        }
        StringBuilder text = new StringBuilder(header);
        if (older == null || older.isEmpty()) {
            return text.toString();
        }
        List<ChatMessage> picks = new ArrayList<>();
        int head = Math.min(2, older.size());
        for (int i = 0; i < head; i++) {
            picks.add(older.get(i));
        }
        int tailFrom = Math.max(head, older.size() - (memory.getBriefLines() - picks.size()));
        for (int i = tailFrom; i < older.size(); i++) {
            picks.add(older.get(i));
        }
        if (!picks.isEmpty()) {
            text.append("；要点：");
        }
        for (ChatMessage message : picks) {
            String line = "；" + line(message, memory.getBriefLineChars());
            if (text.length() + line.length() > budget) {
                break;
            }
            text.append(line);
        }
        return text.toString();
    }

    private String line(ChatMessage message, int max) {
        return ("user".equals(message.getRole()) ? "用户：" : "助手：")
                + trim(message.getContent(), max);
    }

    /** 用户设置超出范围或没有设置时，按 {@code app.ai.memory} 的界限收敛。 */
    @Override
    public int normalizeLimit(Integer value) {
        AiProperties.Memory memory = aiProperties.getMemory();
        if (value == null) {
            return memory.getDefaultLimit();
        }
        return Math.max(memory.getMinLimit(), Math.min(memory.getMaxLimit(), value));
    }

    /** 超长时保留靠后的内容，开头补省略提示。 */
    private String trimFromEnd(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        return "…" + text.substring(text.length() - max + 1);
    }

    private String trim(String value, int max) {
        if (value == null) {
            return "";
        }
        String oneLine = value.replace('\n', ' ');
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max) + "…";
    }
}
