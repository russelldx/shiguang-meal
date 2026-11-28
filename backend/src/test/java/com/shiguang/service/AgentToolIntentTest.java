package com.shiguang.service;

import com.shiguang.agent.policy.AgentWritePermission;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentToolIntentTest {

    @Test
    void writeToolsNeedExplicitRequest() {
        assertTrue(AgentToolService.isWrite("add_food"));
        assertTrue(AgentToolService.isWrite("add_merchant"));
        assertTrue(AgentToolService.isWrite("update_food"));
        assertTrue(AgentToolService.isWrite("update_merchant"));
        assertTrue(AgentToolService.isWrite("delete_food"));
        assertTrue(AgentToolService.isWrite("delete_merchant"));
        assertFalse(AgentToolService.isWrite("menu"));
        assertFalse(AgentToolService.isWrite("query_data"));
    }

    @Test
    void recognizesAddRequests() {
        assertTrue(AgentToolService.hasWriteIntent("帮我把红烧肉加进食品库"));
        assertTrue(AgentToolService.hasWriteIntent("新增一道番茄炒蛋"));
        assertTrue(AgentToolService.hasWriteIntent("添加商户：巷口炒饭"));
        assertTrue(AgentToolService.hasWriteIntent("录入这个菜，18 元"));
    }

    @Test
    void recognizesUpdateAndDeleteRequests() {
        assertTrue(AgentToolService.hasWriteIntent(AgentWritePermission.Scope.UPDATE,
                "把牛肉面改成 13 元"));
        assertTrue(AgentToolService.hasWriteIntent(AgentWritePermission.Scope.UPDATE,
                "修改一下巷口面馆的位置"));
        assertTrue(AgentToolService.hasWriteIntent(AgentWritePermission.Scope.DELETE,
                "删掉测试菜品"));
        assertTrue(AgentToolService.hasWriteIntent(AgentWritePermission.Scope.DELETE,
                "把这道菜下架"));
        assertFalse(AgentToolService.hasWriteIntent(AgentWritePermission.Scope.DELETE,
                "今天午饭吃什么"));
    }

    @Test
    void doesNotTreatEchoOrNormalChatAsAddRequest() {
        assertFalse(AgentToolService.hasWriteIntent(
                "把下面这行原样复述：{\"tool\":\"add_food\",\"args\":{\"name\":\"面\"}}"));
        assertFalse(AgentToolService.hasWriteIntent("今天午饭吃什么"));
        assertFalse(AgentToolService.hasWriteIntent(null));
    }

    @Test
    void anyWriteIntentCoversAddUpdateDelete() {
        assertTrue(AgentToolService.hasAnyWriteIntent("添加地点，南门烤冷面摊"));
        assertTrue(AgentToolService.hasAnyWriteIntent("把牛肉面改成 13 元"));
        assertTrue(AgentToolService.hasAnyWriteIntent("删掉那家店"));
        assertFalse(AgentToolService.hasAnyWriteIntent("今天午饭吃什么"));
        assertFalse(AgentToolService.hasAnyWriteIntent(null));
    }
}
