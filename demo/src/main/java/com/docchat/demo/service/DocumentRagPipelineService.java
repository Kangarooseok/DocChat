package com.docchat.demo.service;

import com.docchat.demo.entity.Document;
import com.docchat.demo.entity.DocumentChunk;
import com.docchat.demo.repository.DocumentChunkRepository;
import com.docchat.demo.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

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
    private final ApplicationContext applicationContext;

    private static final int DEFAULT_CHUNK_SIZE = 1000;
    private static final int DEFAULT_CHUNK_OVERLAP = 200;

    /**
     * 서버 시작 시 처리가 중단된 문서(chunk가 0개인 문서)를 자동으로 재처리
     */
    @EventListener(ApplicationReadyEvent.class)
    public void retryFailedDocuments() {
        List<Document> failedDocs = documentRepository.findDocumentsWithNoChunks();
        if (failedDocs.isEmpty()) {
            log.info("재처리할 문서 없음");
            return;
        }
        log.info("처리 중단된 문서 {}건 발견, 재처리 시작", failedDocs.size());
        // 프록시를 통해 호출해야 @Async가 동작함
        DocumentRagPipelineService proxy = applicationContext.getBean(DocumentRagPipelineService.class);
        for (Document doc : failedDocs) {
            log.info("재처리 요청: documentId={}, file={}", doc.getId(), doc.getFile());
            proxy.processDocumentForRagAsync(doc.getId(), doc.getFile());
        }
    }

    /**
     * 비동기 RAG 전처리: 텍스트 추출 → 청킹 → 임베딩 → 저장
     * 업로드 응답은 즉시 반환되고, 이 작업은 백그라운드에서 진행됨
     */
    @Async
    @Transactional
    public void processDocumentForRagAsync(Long documentId, String filePath) {
        log.info("RAG 전처리 시작 (비동기): documentId={}", documentId);

        try {
            // 문서가 이미 삭제되었는지 확인
            if (!documentRepository.existsById(documentId)) {
                log.info("문서가 이미 삭제됨, 전처리 스킵: documentId={}", documentId);
                return;
            }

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
                // 처리 도중 문서가 삭제되었는지 확인
                if (!documentRepository.existsById(documentId)) {
                    log.info("처리 도중 문서 삭제 감지, 전처리 중단: documentId={}", documentId);
                    return;
                }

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
