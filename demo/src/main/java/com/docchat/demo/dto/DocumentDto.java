package com.docchat.demo.dto;

import com.docchat.demo.entity.Document;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
@AllArgsConstructor
public class DocumentDto {

    private Long id;
    private String fileName;
    private String filePath;
    private LocalDateTime createdAt;
    private int chunkCount; // 0이면 RAG 전처리 중, 1 이상이면 완료

    public static DocumentDto from(Document document) {
        return from(document, 0);
    }

    public static DocumentDto from(Document document, int chunkCount) {
        // file 필드에서 파일명만 추출 (경로 제거)
        String fullPath = document.getFile();
        String fileName = fullPath;
        if (fullPath != null) {
            int lastSep = fullPath.lastIndexOf('/');
            if (lastSep >= 0) {
                fileName = fullPath.substring(lastSep + 1);
            }
            // UUID 접두사 제거 (형식: uuid_원본파일명)
            int underscoreIdx = fileName.indexOf('_');
            if (underscoreIdx > 0 && underscoreIdx < 40) {
                fileName = fileName.substring(underscoreIdx + 1);
            }
        }

        return DocumentDto.builder()
                .id(document.getId())
                .fileName(fileName)
                .filePath(fullPath)
                .createdAt(document.getCreatedAt())
                .chunkCount(chunkCount)
                .build();
    }
}
