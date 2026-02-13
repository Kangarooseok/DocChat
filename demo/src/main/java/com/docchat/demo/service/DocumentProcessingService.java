package com.docchat.demo.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class DocumentProcessingService {

    private final Tika tika = new Tika();

    /**
     * Apache Tika를 사용하여 파일에서 텍스트 추출
     */
    public String extractText(Path filePath) throws IOException {
        log.info("텍스트 추출 시작: {}", filePath.getFileName());
        try (InputStream is = Files.newInputStream(filePath)) {
            String text = tika.parseToString(is);
            log.info("텍스트 추출 완료: {} (길이: {}자)", filePath.getFileName(), text.length());
            return text;
        } catch (TikaException e) {
            throw new IOException("Tika 텍스트 추출 실패: " + e.getMessage(), e);
        }
    }

    /**
     * 텍스트를 chunkSize / chunkOverlap 기준으로 청킹
     */
    public List<String> splitText(String text, int chunkSize, int chunkOverlap) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isBlank()) {
            return chunks;
        }

        // 공백 정리
        text = text.replaceAll("\\s+", " ").trim();

        if (text.length() <= chunkSize) {
            chunks.add(text);
            return chunks;
        }

        // overlap 보정
        if (chunkOverlap >= chunkSize) {
            chunkOverlap = chunkSize / 4;
            log.warn("chunkOverlap이 chunkSize 이상이어서 {}로 보정합니다.", chunkOverlap);
        }

        int step = chunkSize - chunkOverlap; // 한 번에 전진하는 거리 (예: 1000-200=800)

        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());

            // 마지막 청크가 아닌 경우, 문장 경계에서 자르기 시도
            if (end < text.length()) {
                // end 근처(뒤쪽 20%)에서 문장 경계를 찾음
                int searchStart = start + (int)(chunkSize * 0.8);
                String tail = text.substring(searchStart, end);

                // 한국어: ". " 또는 "다. " "요. " 등 / 마침표+공백 / 줄바꿈
                int bp = tail.lastIndexOf(". ");
                if (bp < 0) bp = tail.lastIndexOf(".\n");
                if (bp < 0) bp = tail.lastIndexOf("? ");
                if (bp < 0) bp = tail.lastIndexOf("! ");

                if (bp >= 0) {
                    end = searchStart + bp + 1; // 마침표 포함, 공백 전까지
                }
            }

            String chunk = text.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }

            // 고정 step만큼 전진 (overlap 보장)
            start += step;
        }

        log.info("청킹 완료: {}개 청크 (chunkSize={}, overlap={}, textLength={})",
                chunks.size(), chunkSize, chunkOverlap, text.length());
        return chunks;
    }
}
