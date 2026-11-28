package com.shiguang.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiguang.agent.config.AgentProperties;
import com.shiguang.agent.guard.SensitiveWords;
import com.shiguang.service.impl.AgentToolServiceImpl;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentToolSensitiveArgTest {

    private final ObjectMapper json = new ObjectMapper();
    private final AgentToolService service = new AgentToolServiceImpl(null, null, null, null,
            null, null, null, null, new SensitiveWords(new AgentProperties()));

    @Test
    void refusesToolCallWhenTextArgumentContainsSensitiveWord() throws Exception {
        String result = service.call(1L, call("add_food", "{\"name\":\"验证码\"}"), "加一道菜");

        assertTrue(result.contains("敏感信息"));
    }

    @Test
    void refusesNestedSensitiveArgument() throws Exception {
        String result = service.call(1L,
                call("add_merchant", "{\"name\":\"测试店\",\"location\":\"账号密码在门口\"}"),
                "加一家店");

        assertTrue(result.contains("敏感信息"));
    }

    @Test
    void normalArgumentsReachTheTool() throws Exception {
        String result = service.call(1L,
                call("menu", "{\"mealType\":2}"), "中午吃什么");

        assertFalse(result.contains("敏感信息"));
    }

    private AgentToolService.Call call(String tool, String args) throws Exception {
        JsonNode node = json.readTree(args);
        return new AgentToolService.Call(tool, node);
    }
}
