package com.docchat.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

public class ChatSessionDto {

    @Getter
    @Builder
    @AllArgsConstructor
    public static class SessionResponse {
        private Long id;
        private String title;
        private String lastMessage;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private long messageCount;
        private boolean pinned;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class SearchResult {
        private Long sessionId;
        private String sessionTitle;
        private String matchedMessage;
        private LocalDateTime createdAt;
    }
}
