package com.shiguang.agent.tool;

import com.shiguang.agent.policy.AgentWritePermission;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * 工具按写权限裁剪：未授权的写工具不能出现在模型可见列表里。
 */
class AgentToolCatalogTest {

    private final AgentToolCatalog catalog = new AgentToolCatalog(
            new MealReadTools(mock(ToolInvoker.class)),
            new MealWriteTools(mock(ToolInvoker.class)));

    @Test
    void readToolsAlwaysExposed() {
        Set<String> names = names(catalog.forPermission(new AgentWritePermission(false, false, false)));
        assertTrue(names.containsAll(List.of("recent_meals", "meal_stats", "taste_profile",
                "today_meals", "weather", "menu", "query_data")));
        assertFalse(names.contains("add_food"));
    }

    @Test
    void addOnlyByDefault() {
        Set<String> names = names(catalog.forPermission(AgentWritePermission.DEFAULT));
        assertTrue(names.contains("add_food"));
        assertTrue(names.contains("add_merchant"));
        assertFalse(names.contains("update_food"));
        assertFalse(names.contains("delete_food"));
    }

    @Test
    void allWritesWhenGranted() {
        Set<String> names = names(catalog.forPermission(new AgentWritePermission(true, true, true)));
        assertTrue(names.containsAll(List.of("add_food", "add_merchant", "update_food",
                "update_merchant", "delete_food", "delete_merchant")));
        assertEquals(13, names.size());
    }

    private Set<String> names(List<ToolCallback> callbacks) {
        return callbacks.stream().map(c -> c.getToolDefinition().name()).collect(Collectors.toSet());
    }
}
