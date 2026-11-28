package com.shiguang.service;

import com.shiguang.domain.dto.ChatDtos;

import java.util.List;

/**
 * 聊天式推荐：意图路由 -> 工具/规则/大模型 -> 结构化回复。
 */
public interface ChatService {

    ChatDtos.ChatReply chat(ChatDtos.ChatReq req);

    /**
     * @param blockedVerdict 过滤器判定的拦截类型；为空时服务层再自查一次，
     *                       保证绕过 Web 层直接调用也不会把危险输入交给模型
     */
    ChatDtos.ChatReply chat(ChatDtos.ChatReq req, String blockedVerdict);

    List<ChatDtos.ConversationVo> conversations();

    List<ChatDtos.MessageVo> messages(Long conversationId);
}
