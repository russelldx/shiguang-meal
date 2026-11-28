package com.shiguang.agent.policy;

import com.shiguang.domain.entity.UserSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentWritePermissionTest {

    @Test
    void defaultsToAddOnly() {
        AgentWritePermission permission = AgentWritePermission.of(null);
        assertTrue(permission.isAdd());
        assertFalse(permission.isUpdate());
        assertFalse(permission.isDelete());
        assertTrue(permission.allows(AgentWritePermission.Scope.ADD));
        assertFalse(permission.allows(AgentWritePermission.Scope.UPDATE));
        assertFalse(permission.allows(AgentWritePermission.Scope.DELETE));
    }

    @Test
    void readsStoredFlagsAndFallsBackPerField() {
        UserSetting setting = new UserSetting();
        setting.setAgentAllowAdd(0);
        setting.setAgentAllowUpdate(1);
        // agentAllowDelete 为 null，按默认关闭
        AgentWritePermission permission = AgentWritePermission.of(setting);
        assertFalse(permission.isAdd());
        assertTrue(permission.isUpdate());
        assertFalse(permission.isDelete());
    }

    @Test
    void mapsEveryWriteToolToItsScope() {
        assertEquals(AgentWritePermission.Scope.ADD,
                AgentWritePermission.scopeOf("add_food"));
        assertEquals(AgentWritePermission.Scope.UPDATE,
                AgentWritePermission.scopeOf("update_merchant"));
        assertEquals(AgentWritePermission.Scope.UPDATE,
                AgentWritePermission.scopeOf("update_food"));
        assertEquals(AgentWritePermission.Scope.DELETE,
                AgentWritePermission.scopeOf("delete_food"));
        assertEquals(AgentWritePermission.Scope.DELETE,
                AgentWritePermission.scopeOf("delete_merchant"));
        assertEquals(null, AgentWritePermission.scopeOf("menu"));
        assertEquals(null, AgentWritePermission.scopeOf(null));
    }

    @Test
    void denialTellsUserWhereToGrant() {
        AgentWritePermission permission = AgentWritePermission.DEFAULT;
        String update = permission.denial(AgentWritePermission.Scope.UPDATE);
        assertTrue(update.contains("我的"));
        assertTrue(update.contains("修改"));
        assertTrue(update.contains("不要声称"));
        String delete = permission.denial(AgentWritePermission.Scope.DELETE);
        assertTrue(delete.contains("删除"));
    }
}
