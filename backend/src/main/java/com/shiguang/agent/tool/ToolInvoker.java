package com.shiguang.agent.tool;

import com.shiguang.service.AgentToolService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 工具调用的统一入口：校验上下文与预算后交给业务服务执行。
 *
 * <p>注解方法只负责把参数整理成 Map，真正的查询与写入仍在
 * {@link AgentToolService} 里，权限判定与用户隔离只留一份实现。</p>
 */
@Component
@RequiredArgsConstructor
public class ToolInvoker {

    private final AgentToolService service;

    public String call(ToolContext context, String tool, Map<String, Object> args) {
        String refusal = ToolGuard.acquire(context);
        if (refusal != null) {
            return refusal;
        }
        Long userId = ToolGuard.userId(context);
        if (userId == null) {
            return ToolGuard.NO_USER;
        }
        return service.call(userId, tool, args, ToolGuard.userMessage(context));
    }
}
