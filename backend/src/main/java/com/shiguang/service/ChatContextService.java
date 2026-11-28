package com.shiguang.service;

import com.shiguang.domain.entity.ChatMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 聊天上下文：按用户设置的限额保留近期原文，更早的内容压缩成要点。
 */
public interface ChatContextService {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class Context {

        private String recent;
        private String brief;
        private List<ChatMessage> recentMessages;
        private int total;
        private int limit;
        private int injectLimit;
        private int injectedChars;
        private int omitted;
        private boolean compressed;

        public boolean empty() {
            return total == 0;
        }

        /** 给前端的上下文状态提示：记忆上限与本次是否压缩。 */
        public String note() {
            String base = "记忆上限 " + ChatContextService.limitText(limit);
            if (compressed) {
                if (limit > injectLimit) {
                    return base + " · 超出单次注入，压缩 " + omitted + " 条";
                }
                return base + " · 更早 " + omitted + " 条已压缩";
            }
            if (total == 0) {
                return base + " · 新对话";
            }
            return base + " · 已带入全部 " + total + " 条";
        }
    }

    Context build(long conversationId);

    Context build(long conversationId, Integer rawLimit);

    /** 用户设置超出范围或没有设置时，按 {@code app.ai.memory} 的界限收敛。 */
    int normalizeLimit(Integer value);

    static String limitText(int limit) {
        if (limit >= 1000 && limit % 1000 == 0) {
            return (limit / 1000) + "k";
        }
        if (limit >= 1000) {
            return Math.round(limit / 100.0) / 10.0 + "k";
        }
        return String.valueOf(limit);
    }
}
