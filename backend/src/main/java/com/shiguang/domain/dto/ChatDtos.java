package com.shiguang.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 聊天式推荐与对话历史。
 */
public final class ChatDtos {

    private ChatDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatReq {

        @NotBlank(message = "说点什么吧")
        @Size(max = 500, message = "一次最多 500 字")
        private String message;

        private Long conversationId;
        private Boolean newSession;

        @Min(value = 1, message = "餐次不合法")
        @Max(value = 4, message = "餐次不合法")
        private Integer mealType;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatReply {

        private Long conversationId;
        private String routeCode;
        private String routeName;
        private String answer;
        private List<RecommendDtos.FoodCard> foods;
        private List<String> suggestions;
        private boolean fallback;
        private String mealLabel;
        private String contextNote;
        private Integer mealType;

        /** 兼容只带前八个字段的调用。 */
        public ChatReply(Long conversationId, String routeCode, String routeName,
                         String answer, List<RecommendDtos.FoodCard> foods,
                         List<String> suggestions, boolean fallback, String mealLabel) {
            this(conversationId, routeCode, routeName, answer, foods, suggestions,
                    fallback, mealLabel, null, null);
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConversationVo {

        private Long id;
        private String title;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MessageVo {

        private Long id;
        private String role;
        private String content;
        private LocalDateTime createdAt;
    }
}
