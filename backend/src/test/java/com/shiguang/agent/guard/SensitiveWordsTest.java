package com.shiguang.agent.guard;

import com.shiguang.agent.config.AgentProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SensitiveWordsTest {

    @Test
    void loadsBundledWordList() {
        SensitiveWords words = new SensitiveWords(new AgentProperties());

        assertTrue(words.contains("我的银行卡密码是 123456"));
        assertTrue(words.contains("验证码多少"));
        assertTrue(words.contains("家庭住址是哪里"));
    }

    @Test
    void catchesBareNumbers() {
        SensitiveWords words = new SensitiveWords(new AgentProperties());

        assertTrue(words.contains("电话 13812345678"));
        assertTrue(words.contains("身份证 110101199003071234"));
        assertFalse(words.contains("今天花了 12345 元"));
    }

    @Test
    void matchesCustomWordsIgnoringCase() {
        SensitiveWords words = new SensitiveWords(List.of("PassWord", "账号密码"));

        assertTrue(words.contains("my PASSWORD is x"));
        assertTrue(words.contains("帮我记住账号密码"));
        assertFalse(words.contains("今天吃什么"));
    }

    @Test
    void ignoresBlankInput() {
        SensitiveWords words = new SensitiveWords(new AgentProperties());

        assertFalse(words.contains(null));
        assertFalse(words.contains("   "));
        assertFalse(words.contains("牛肉面 12 元"));
    }
}
