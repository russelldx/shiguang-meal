package com.shiguang.service;

import com.shiguang.agent.config.AiProperties;
import com.shiguang.service.impl.ChatContextServiceImpl;
import com.shiguang.domain.entity.ChatMessage;
import com.shiguang.mapper.ChatMessageMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatContextServiceTest {

    @Test
    void keepsAllMessagesWhenUnderLimit() {
        ChatMessageMapper mapper = mock(ChatMessageMapper.class);
        when(mapper.selectCount(any())).thenReturn(12L);
        when(mapper.selectList(any())).thenReturn(desc(12));
        ChatContextService service = new ChatContextServiceImpl(mapper, new AiProperties());

        var context = service.build(9L, 400_000);

        assertEquals(12, context.getTotal());
        assertEquals(0, context.getOmitted());
        assertFalse(context.isCompressed());
        assertTrue(context.getBrief().isEmpty());
        assertTrue(context.getRecent().contains("第12条"));
        assertTrue(context.getRecent().contains("第1条"));
        assertTrue(context.note().contains("400k"));
        assertTrue(context.note().contains("全部 12 条"));
    }

    @Test
    void compressesOlderMessagesWhenOverLimit() {
        ChatMessageMapper mapper = mock(ChatMessageMapper.class);
        when(mapper.selectCount(any())).thenReturn(100L);
        when(mapper.selectList(any())).thenReturn(desc(100, 80));
        ChatContextService service = new ChatContextServiceImpl(mapper, new AiProperties());

        var context = service.build(9L, 3000);

        assertTrue(context.isCompressed());
        assertTrue(context.getOmitted() > 0);
        assertTrue(context.getBrief().contains("已压缩"));
        assertTrue(context.getRecent().contains("更早的消息已压缩"));
        assertTrue(context.getInjectedChars() <= 3000);
        assertTrue(context.note().contains("3k"));
        assertTrue(context.note().contains("已压缩"));
    }

    @Test
    void hugeConversationStaysUnderInjectionCap() {
        ChatMessageMapper mapper = mock(ChatMessageMapper.class);
        when(mapper.selectCount(any())).thenReturn(1500L);
        when(mapper.selectList(any())).thenReturn(desc(1500, 100));
        ChatContextService service = new ChatContextServiceImpl(mapper, new AiProperties());

        var context = service.build(9L, 400_000);

        assertTrue(context.isCompressed());
        assertTrue(context.getInjectedChars() <= 100_000);
        assertTrue(context.note().contains("400k"));
        assertTrue(context.note().contains("超出单次注入"));
    }

    @Test
    void clampsLimitAndFormatsText() {
        ChatContextService service = new ChatContextServiceImpl(mock(ChatMessageMapper.class),
                new AiProperties());
        assertEquals(1_000, service.normalizeLimit(1));
        assertEquals(400_000, service.normalizeLimit(999_999));
        assertEquals(400_000, service.normalizeLimit(null));
        assertEquals("400k", ChatContextService.limitText(400_000));
        assertEquals("1.5k", ChatContextService.limitText(1_500));
    }

    @Test
    void emptyConversationHasNoContext() {
        ChatMessageMapper mapper = mock(ChatMessageMapper.class);
        when(mapper.selectCount(any())).thenReturn(0L);
        ChatContextService service = new ChatContextServiceImpl(mapper, new AiProperties());

        var context = service.build(9L, 8000);

        assertTrue(context.empty());
        assertEquals("", context.getRecent());
        assertEquals("", context.getBrief());
        assertTrue(context.note().contains("新对话"));
    }

    private List<ChatMessage> desc(int count) {
        return desc(count, 6);
    }

    /** 按数据库返回顺序（id 倒序）构造消息，content 长度约 chars。 */
    private List<ChatMessage> desc(int count, int chars) {
        List<ChatMessage> list = new ArrayList<>();
        for (int i = count; i >= 1; i--) {
            String text = "第" + i + "条";
            StringBuilder content = new StringBuilder(text);
            while (content.length() < chars) {
                content.append("吃饭记录");
            }
            list.add(msg(i, i % 2 == 0 ? "assistant" : "user", content.toString()));
        }
        return list;
    }

    private ChatMessage msg(long id, String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setRole(role);
        message.setContent(content);
        return message;
    }
}
