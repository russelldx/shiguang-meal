package com.shiguang.agent.policy;

import com.shiguang.domain.entity.UserSetting;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 聊天助手的写权限：默认只允许新增，修改与删除要用户在我的里单独打开。
 *
 * <p>工具清单和实际调用都走同一份判定，避免“清单里没列、调用却能过”
 * 这种前后不一致。只读工具不属于写操作，不受这里限制。</p>
 */
@Getter
@AllArgsConstructor
public class AgentWritePermission {

    public static final AgentWritePermission DEFAULT = new AgentWritePermission(true, false, false);

    private final boolean add;
    private final boolean update;
    private final boolean delete;

    public enum Scope {
        ADD, UPDATE, DELETE
    }

    /** 从用户设置取值；字段缺失时按默认权限（只开新增）处理。 */
    public static AgentWritePermission of(UserSetting setting) {
        if (setting == null) {
            return DEFAULT;
        }
        return new AgentWritePermission(flag(setting.getAgentAllowAdd(), true),
                flag(setting.getAgentAllowUpdate(), false),
                flag(setting.getAgentAllowDelete(), false));
    }

    private static boolean flag(Integer value, boolean fallback) {
        return value == null ? fallback : value == 1;
    }

    /** 工具名对应的写操作类型；只读工具返回 null。 */
    public static Scope scopeOf(String tool) {
        if (tool == null) {
            return null;
        }
        return switch (tool) {
            case "add_merchant", "add_food" -> Scope.ADD;
            case "update_merchant", "update_food" -> Scope.UPDATE;
            case "delete_merchant", "delete_food" -> Scope.DELETE;
            default -> null;
        };
    }

    public boolean allows(Scope scope) {
        if (scope == null) {
            return true;
        }
        return switch (scope) {
            case ADD -> add;
            case UPDATE -> update;
            case DELETE -> delete;
        };
    }

    /** 交给模型的拒绝说明：只说需要去我的开权限，不许声称已经操作。 */
    public String denial(Scope scope) {
        String action = switch (scope) {
            case ADD -> "新增";
            case UPDATE -> "修改";
            case DELETE -> "删除";
        };
        return "当前没有开启" + action + "权限。直接告诉用户：到「我的 → 偏好设置 → AI 写权限」"
                + "打开“" + action + "菜品与商户”后再试；不要声称已经" + action + "。";
    }
}
