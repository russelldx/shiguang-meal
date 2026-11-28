package com.shiguang.agent.tool;

import com.shiguang.agent.policy.AgentWritePermission;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工具登记表：启动时把带 {@code @Tool} 注解的 Bean 转成回调，按用户权限裁剪。
 *
 * <p>未授权的写工具不会出现在模型可见的工具列表里，系统提示词不必再列清单；
 * 新增工具只需加一个 {@code @Tool} 方法，不用改这里。</p>
 */
@Slf4j
@Component
public class AgentToolCatalog {

    private final Map<String, ToolCallback> callbacks = new LinkedHashMap<>();

    public AgentToolCatalog(MealReadTools readTools, MealWriteTools writeTools) {
        MethodToolCallbackProvider provider = MethodToolCallbackProvider.builder()
                .toolObjects(readTools, writeTools)
                .build();
        for (ToolCallback callback : provider.getToolCallbacks()) {
            callbacks.put(callback.getToolDefinition().name(), callback);
        }
        log.info("注册工具 {} 个: {}", callbacks.size(), callbacks.keySet());
    }

    /** 当前用户可用的全部工具：只读工具常开，写工具按权限开关。 */
    public List<ToolCallback> forPermission(AgentWritePermission permission) {
        List<ToolCallback> allowed = new ArrayList<>();
        for (Map.Entry<String, ToolCallback> entry : callbacks.entrySet()) {
            AgentWritePermission.Scope scope = AgentWritePermission.scopeOf(entry.getKey());
            if (scope == null || permission.allows(scope)) {
                allowed.add(entry.getValue());
            }
        }
        return allowed;
    }

    public Set<String> names() {
        return Set.copyOf(callbacks.keySet());
    }
}
