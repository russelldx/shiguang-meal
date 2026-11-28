package com.shiguang.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.shiguang.agent.policy.AgentWritePermission;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 聊天助手的工具实现：让模型按需查用户自己的记录，或在用户明确要求时写入商户/菜品。
 */
public interface AgentToolService {

    /** 一次工具调用：工具名 + 已整理好的参数。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class Call {

        private String tool;
        private JsonNode args;
    }

    /** 工具声明在 agent.tool 包，这里按工具名分发；参数已由注解方法整理成 Map。 */
    String call(long userId, String tool, Map<String, Object> args, String userMessage);

    String call(long userId, Call call, String userMessage);

    static boolean isWrite(String tool) {
        return AgentWritePermission.scopeOf(tool) != null;
    }

    /** 写入必须由用户这句话里的明确动作触发，防止模型把复述内容当成写请求。 */
    static boolean hasWriteIntent(String message) {
        return hasWriteIntent(AgentWritePermission.Scope.ADD, message);
    }

    /** 新增、修改、删除任一动作；用于把写库请求交给带工具的通路。 */
    static boolean hasAnyWriteIntent(String message) {
        return hasWriteIntent(AgentWritePermission.Scope.ADD, message)
                || hasWriteIntent(AgentWritePermission.Scope.UPDATE, message)
                || hasWriteIntent(AgentWritePermission.Scope.DELETE, message);
    }

    static boolean hasWriteIntent(AgentWritePermission.Scope scope, String message) {
        if (message == null) {
            return false;
        }
        String[] words = switch (scope) {
            case ADD -> new String[]{"新增", "添加", "加进", "加入", "加到",
                    "录入", "建一个", "创建", "加个菜", "加一道", "补一道"};
            case UPDATE -> new String[]{"修改", "改成", "改为", "改价", "调价", "调整",
                    "更新", "改名", "换价", "换个价"};
            case DELETE -> new String[]{"删除", "删掉", "删了", "移除", "去掉", "下架", "清除"};
        };
        for (String word : words) {
            if (message.contains(word)) {
                return true;
            }
        }
        return false;
    }
}
