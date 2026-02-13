package com.docchat.demo.dto;

import com.docchat.demo.entity.LLMModel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class LLMModelRequest {

    @NotBlank(message = "이름은 필수입니다")
    @Size(max = 100, message = "이름은 100자 이하여야 합니다")
    private String name;

    @NotNull(message = "모델 타입은 필수입니다")
    private LLMModel.ModelType modelType;

    @NotBlank(message = "제공자는 필수입니다")
    @Size(max = 50, message = "제공자는 50자 이하여야 합니다")
    private String provider;

    @Size(max = 500, message = "API 키는 500자 이하여야 합니다")
    private String apiKey;

    @Size(max = 500, message = "모델 경로는 500자 이하여야 합니다")
    private String modelPath;

    private Boolean isActive;

    public LLMModel toEntity() {
        return LLMModel.builder()
                .name(name)
                .modelType(modelType)
                .provider(provider)
                .apiKey(apiKey)
                .modelPath(modelPath)
                .isActive(isActive != null ? isActive : true)
                .build();
    }
}
