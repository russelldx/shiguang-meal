package com.shiguang.agent.response;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模型回答里的快捷选项解析。
 */
class ChatChoicesTest {

    @Test
    void markerIsExtractedAndRemoved() {
        ChatChoices.Result result = ChatChoices.parse("""
                干锅五花肉已经加好了，16.5 元，二食堂一楼，午餐可选。
                [[choices:设成晚餐可选|只留午餐]]""");

        assertEquals("干锅五花肉已经加好了，16.5 元，二食堂一楼，午餐可选。", result.getAnswer());
        assertEquals(List.of("设成晚餐可选", "只留午餐"), result.getChoices());
    }

    @Test
    void fullWidthSeparatorAndChineseColon() {
        ChatChoices.Result result = ChatChoices.parse("要现在记下来吗？\n[[choices：要｜不用]]");

        assertEquals("要现在记下来吗？", result.getAnswer());
        assertEquals(List.of("要", "不用"), result.getChoices());
    }

    @Test
    void yesNoQuestionGetsFallbackChoices() {
        ChatChoices.Result result = ChatChoices.parse("要把它也设成晚餐可选吗？");

        assertEquals(List.of("要", "不用"), result.getChoices());
    }

    @Test
    void alternativeQuestionGetsBothSides() {
        ChatChoices.Result result = ChatChoices.parse("你想设成晚餐还是只留午餐？");

        assertEquals(List.of("设成晚餐", "只留午餐"), result.getChoices());
    }

    @Test
    void openQuestionKeepsNoChoices() {
        ChatChoices.Result result = ChatChoices.parse("今天想吃点什么？");

        assertTrue(result.getChoices().isEmpty());
        assertEquals("今天想吃点什么？", result.getAnswer());
    }

    @Test
    void onlyMarkerBecomesPrompt() {
        ChatChoices.Result result = ChatChoices.parse("[[choices:要|不用]]");

        assertEquals("选一个就好：", result.getAnswer());
        assertEquals(List.of("要", "不用"), result.getChoices());
    }

    @Test
    void duplicatesAndOverlongItemsAreDropped() {
        ChatChoices.Result result = ChatChoices.parse(
                "[[choices:要|要|这是一段明显超过二十四个字长度限制的选项文案不应该展示出来|不用]]");

        assertEquals(List.of("要", "不用"), result.getChoices());
    }

    @Test
    void nullIsSafe() {
        assertEquals("", ChatChoices.parse(null).getAnswer());
        assertTrue(ChatChoices.parse(null).getChoices().isEmpty());
    }
}
