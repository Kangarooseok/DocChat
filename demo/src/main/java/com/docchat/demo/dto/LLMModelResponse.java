package com.docchat.demo.dto;

import com.docchat.demo.entity.LLMModel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
@AllArgsConstructor
public class LLMModelResponse {

    private Long id;
    private String name;
    private LLMModel.ModelType modelType;
    private String provider;
    private String apiKey;
    private String modelPath;
    private String ollamaModelName;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static LLMModelResponse from(LLMModel llmModel) {
        return LLMModelResponse.builder()
                .id(llmModel.getId())
                .name(llmModel.getName())
                .modelType(llmModel.getModelType())
                .provider(llmModel.getProvider())
                .apiKey(llmModel.getApiKey())
                .modelPath(llmModel.getModelPath())
                .ollamaModelName(llmModel.getOllamaModelName())
                .isActive(llmModel.getIsActive())
                .createdAt(llmModel.getCreatedAt())
                .updatedAt(llmModel.getUpdatedAt())
                .build();
    }
}
