package com.shiguang.agent.memory;

import com.shiguang.agent.config.AiProperties;
import com.shiguang.domain.entity.ChatMessage;
import com.shiguang.service.ChatContextService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DbChatMemoryTest {

    @Test
    void reusesPreparedContextAndRestoresRoles() {
        ChatContextService contextService = mock(ChatContextService.class);
        var context = context(message(1, "user", "最近在减肥"),
                message(2, "assistant", "那少吃点油炸的"));
        when(contextService.build(9L, 8000)).thenReturn(context);
        DbChatMemory memory = new DbChatMemory(contextService, new AiProperties());

        assertSame(context, memory.prepare(9L, 8000));
        List<Message> messages = memory.get("9");

        assertEquals(2, messages.size());
        assertTrue(messages.get(0) instanceof UserMessage);
        assertTrue(messages.get(1) instanceof AssistantMessage);
        assertEquals("那少吃点油炸的", messages.get(1).getText());
        verify(contextService, times(1)).build(9L, 8000);
    }

    @Test
    void rebuildsAfterRelease() {
        ChatContextService contextService = mock(ChatContextService.class);
        when(contextService.build(9L, 8000)).thenReturn(context(message(1, "user", "你好")));
        when(contextService.build(9L, null)).thenReturn(context(message(2, "user", "在吗")));
        DbChatMemory memory = new DbChatMemory(contextService, new AiProperties());

        memory.prepare(9L, 8000);
        memory.release(9L);

        assertEquals("在吗", memory.get("9").get(0).getText());
        verify(contextService).build(9L, 8000);
        verify(contextService).build(9L, null);
    }

    @Test
    void trimsLongMessageToConfiguredChars() {
        ChatContextService contextService = mock(ChatContextService.class);
        AiProperties properties = new AiProperties();
        properties.getMemory().setMessageChars(10);
        when(contextService.build(9L, null))
                .thenReturn(context(message(1, "user", "0123456789abcdef")));
        DbChatMemory memory = new DbChatMemory(contextService, properties);

        String text = memory.get("9").get(0).getText();

        assertEquals(11, text.length());
        assertTrue(text.endsWith("…"));
    }

    @Test
    void ignoresUnknownConversationId() {
        ChatContextService contextService = mock(ChatContextService.class);
        DbChatMemory memory = new DbChatMemory(contextService, new AiProperties());

        assertTrue(memory.get("第9号对话").isEmpty());
        verifyNoInteractions(contextService);
    }

    private ChatContextService.Context context(ChatMessage... messages) {
        return new ChatContextService.Context("", "", List.of(messages),
                messages.length, 400_000, 100_000, 0, 0, false);
    }

    private ChatMessage message(long id, String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setRole(role);
        message.setContent(content);
        return message;
    }
}
