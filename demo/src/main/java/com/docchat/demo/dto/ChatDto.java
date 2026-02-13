package com.docchat.demo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public class ChatDto {

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Request {

        @NotBlank(message = "메시지를 입력해주세요")
        private String message;

        // RAG: 체크된 문서 ID 목록
        private List<Long> documentIds;

        // 대화 세션 ID (null이면 새 세션 자동 생성)
        private Long sessionId;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class Response {

        private Long id;
        private Long sessionId;
        private String message;
        private String response;
        private String llmName;
        private LocalDateTime createdAt;

        // 에러 정보
        private boolean error;
        private String errorModel;   // 오류 발생 모델명 (예: "Claude", "ChatGPT")
        private int errorCode;       // HTTP 상태 코드 (예: 400, 401, 429)
        private String errorCause;   // 사용자 친화적 원인 설명

        // RAG 근거 정보
        private List<ReferenceChunk> references;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ReferenceChunk {
        private String content;       // 청크 원문
        private String documentId;    // 출처 문서 ID
        private String chunkIndex;    // 청크 순서
        private double score;         // 유사도 점수
    }
}
