package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.ChatDtos;
import com.shiguang.filter.SafetyFilter;
import com.shiguang.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "聊天式推荐")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @Operation(summary = "发消息（不传 conversationId 会自动新建对话）")
    @PostMapping
    public Result<ChatDtos.ChatReply> chat(@Valid @RequestBody ChatDtos.ChatReq req,
                                           HttpServletRequest request) {
        String verdict = (String) request.getAttribute(SafetyFilter.VERDICT_ATTR);
        return Result.ok(chatService.chat(req, verdict));
    }

    @Operation(summary = "我的对话列表")
    @GetMapping("/conversations")
    public Result<List<ChatDtos.ConversationVo>> conversations() {
        return Result.ok(chatService.conversations());
    }

    @Operation(summary = "对话消息")
    @GetMapping("/conversations/{id}/messages")
    public Result<List<ChatDtos.MessageVo>> messages(@PathVariable Long id) {
        return Result.ok(chatService.messages(id));
    }
}
