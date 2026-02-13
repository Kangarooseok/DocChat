package com.docchat.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class UserSettingDto {

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UploadSettings {
        private Long llmId;
        private String promptText;
        private Integer chunkSize;
        private Integer chunkOverlap;
    }
}
