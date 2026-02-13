package com.docchat.demo.service;

import com.docchat.demo.entity.Document;
import com.docchat.demo.entity.DocumentChunk;
import com.docchat.demo.repository.DocumentChunkRepository;
import com.docchat.demo.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * 문서 RAG 전처리를 비동기로 처리하는 서비스
 * @Async가 동작하려면 호출하는 곳과 다른 Bean이어야 함
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentRagPipelineService {

    private final DocumentChunkRepository chunkRepository;
    private final DocumentRepository documentRepository;
    private final DocumentProcessingService processingService;
    private final EmbeddingService embeddingService;

    private static final int DEFAULT_CHUNK_SIZE = 1000;
    private static final int DEFAULT_CHUNK_OVERLAP = 200;

    /**
     * 비동기 RAG 전처리: 텍스트 추출 → 청킹 → 임베딩 → 저장
     * 업로드 응답은 즉시 반환되고, 이 작업은 백그라운드에서 진행됨
     */
    @Async
    @Transactional
    public void processDocumentForRagAsync(Long documentId, String filePath) {
        log.info("RAG 전처리 시작 (비동기): documentId={}", documentId);

        try {
            Document document = documentRepository.findById(documentId)
                    .orElseThrow(() -> new IllegalArgumentException("문서를 찾을 수 없습니다: " + documentId));

            Path path = Path.of(filePath);

            // ① 텍스트 추출
            String text = processingService.extractText(path);
            if (text == null || text.isBlank()) {
                log.warn("텍스트 추출 결과가 비어있습니다: {}", path.getFileName());
                return;
            }

            // ② 청킹
            int chunkSize = document.getChunkSize() != null ? document.getChunkSize() : DEFAULT_CHUNK_SIZE;
            int chunkOverlap = document.getChunkOverlap() != null ? document.getChunkOverlap() : DEFAULT_CHUNK_OVERLAP;
            List<String> chunks = processingService.splitText(text, chunkSize, chunkOverlap);

            if (chunks.isEmpty()) {
                log.warn("청킹 결과가 비어있습니다: {}", path.getFileName());
                return;
            }

            // ③ 각 청크별 임베딩 생성 + DB 저장 + InMemoryStore 추가
            for (int i = 0; i < chunks.size(); i++) {
                String chunkContent = chunks.get(i);

                // 임베딩 생성
                float[] vector = embeddingService.embed(chunkContent);
                String embeddingStr = embeddingService.embeddingToString(vector);

                // DB 저장
                DocumentChunk chunk = DocumentChunk.builder()
                        .document(document)
                        .chunkIndex(i)
                        .content(chunkContent)
                        .embedding(embeddingStr)
                        .build();
                DocumentChunk savedChunk = chunkRepository.save(chunk);

                // InMemoryStore에 추가
                embeddingService.addToStore(chunkContent, document.getId(), savedChunk.getId(), i);

                log.info("청크 임베딩 완료: documentId={}, chunk {}/{}", document.getId(), i + 1, chunks.size());
            }

            log.info("RAG 전처리 완료 (비동기): documentId={}, {}개 청크 생성", documentId, chunks.size());

        } catch (Exception e) {
            log.error("RAG 전처리 실패 (비동기): documentId={}, 오류: {}", documentId, e.getMessage(), e);
        }
    }
}
