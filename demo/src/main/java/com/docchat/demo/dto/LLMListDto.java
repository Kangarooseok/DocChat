package com.docchat.demo.dto;

import com.docchat.demo.entity.LLMList;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

public class LLMListDto {

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRequest {

        @NotBlank(message = "이름은 필수입니다")
        @Size(max = 100, message = "이름은 100자 이하여야 합니다")
        private String name;

        @NotNull(message = "모델 타입은 필수입니다")
        private LLMList.ModelType modelType;

        @NotBlank(message = "모델 제공자는 필수입니다")
        @Size(max = 50, message = "모델 제공자는 50자 이하여야 합니다")
        private String modelProvider;

        @Size(max = 500, message = "API 키는 500자 이하여야 합니다")
        private String modelApiKey;

        public LLMList toEntity() {
            return LLMList.builder()
                    .name(name)
                    .modelType(modelType)
                    .modelProvider(modelProvider)
                    .modelApiKey(modelApiKey)
                    .build();
        }
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateRequest {

        @NotBlank(message = "이름은 필수입니다")
        @Size(max = 100, message = "이름은 100자 이하여야 합니다")
        private String name;

        @NotNull(message = "모델 타입은 필수입니다")
        private LLMList.ModelType modelType;

        @NotBlank(message = "모델 제공자는 필수입니다")
        @Size(max = 50, message = "모델 제공자는 50자 이하여야 합니다")
        private String modelProvider;

        @Size(max = 500, message = "API 키는 500자 이하여야 합니다")
        private String modelApiKey;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class Response {

        private Long id;
        private String name;
        private LLMList.ModelType modelType;
        private String modelProvider;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public static Response from(LLMList llmList) {
            return Response.builder()
                    .id(llmList.getId())
                    .name(llmList.getName())
                    .modelType(llmList.getModelType())
                    .modelProvider(llmList.getModelProvider())
                    .createdAt(llmList.getCreatedAt())
                    .updatedAt(llmList.getUpdatedAt())
                    .build();
        }
    }
}
