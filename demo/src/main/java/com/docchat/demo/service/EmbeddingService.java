package com.docchat.demo.service;

import com.docchat.demo.entity.DocumentChunk;
import com.docchat.demo.repository.DocumentChunkRepository;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class EmbeddingService {

    private final DocumentChunkRepository chunkRepository;

    private EmbeddingModel embeddingModel;
    private InMemoryEmbeddingStore<TextSegment> embeddingStore;

    @Value("${ollama.embedding.base-url}")
    private String ollamaBaseUrl;

    @Value("${ollama.embedding.model-name}")
    private String modelName;

    public EmbeddingService(DocumentChunkRepository chunkRepository) {
        this.chunkRepository = chunkRepository;
    }

    @PostConstruct
    public void init() {
        // Ollama 임베딩 모델 초기화
        this.embeddingModel = OllamaEmbeddingModel.builder()
                .baseUrl(ollamaBaseUrl)
                .modelName(modelName)
                .timeout(Duration.ofMinutes(5))
                .build();
        log.info("Ollama 임베딩 모델 초기화: {} ({})", modelName, ollamaBaseUrl);

        // InMemory 벡터 스토어 초기화
        this.embeddingStore = new InMemoryEmbeddingStore<>();

        // DB에서 기존 청크 로드
        loadChunksFromDB();
    }

    /**
     * 앱 시작 시 MySQL에서 청크를 로드하여 InMemoryStore에 적재
     */
    private void loadChunksFromDB() {
        List<DocumentChunk> allChunks = chunkRepository.findAll();
        if (allChunks.isEmpty()) {
            log.info("DB에 저장된 청크가 없습니다.");
            return;
        }

        int loaded = 0;
        for (DocumentChunk chunk : allChunks) {
            try {
                float[] vector = parseEmbedding(chunk.getEmbedding());
                Embedding embedding = Embedding.from(vector);

                TextSegment segment = TextSegment.from(
                        chunk.getContent(),
                        dev.langchain4j.data.document.Metadata.from(Map.of(
                                "documentId", String.valueOf(chunk.getDocument().getId()),
                                "chunkId", String.valueOf(chunk.getId()),
                                "chunkIndex", String.valueOf(chunk.getChunkIndex())
                        ))
                );

                embeddingStore.add(embedding, segment);
                loaded++;
            } catch (Exception e) {
                log.warn("청크 로드 실패 (id={}): {}", chunk.getId(), e.getMessage());
            }
        }
        log.info("InMemoryStore 로드 완료: {}/{}개 청크", loaded, allChunks.size());
    }

    /**
     * 텍스트를 임베딩 벡터로 변환
     */
    public float[] embed(String text) {
        Embedding embedding = embeddingModel.embed(text).content();
        return embedding.vector();
    }

    /**
     * 텍스트를 임베딩하고 InMemoryStore에 추가
     */
    public void addToStore(String text, Long documentId, Long chunkId, int chunkIndex) {
        Embedding embedding = embeddingModel.embed(text).content();

        TextSegment segment = TextSegment.from(
                text,
                dev.langchain4j.data.document.Metadata.from(Map.of(
                        "documentId", String.valueOf(documentId),
                        "chunkId", String.valueOf(chunkId),
                        "chunkIndex", String.valueOf(chunkIndex)
                ))
        );

        embeddingStore.add(embedding, segment);
    }

    /**
     * 선택된 문서 ID 목록에서 유사 청크 검색 (Top-K)
     */
    public List<EmbeddingMatch<TextSegment>> search(String query, List<Long> documentIds, int maxResults, double minScore) {
        Embedding queryEmbedding = embeddingModel.embed(query).content();

        // 전체 검색 후 documentId 필터링
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(maxResults * 3) // 필터링을 위해 여유분 검색
                .minScore(minScore)
                .build();

        EmbeddingSearchResult<TextSegment> result = embeddingStore.search(request);

        // documentId 기반 필터링
        List<String> docIdStrings = documentIds.stream()
                .map(String::valueOf)
                .collect(Collectors.toList());

        return result.matches().stream()
                .filter(match -> {
                    String docId = match.embedded().metadata().getString("documentId");
                    return docIdStrings.contains(docId);
                })
                .limit(maxResults)
                .collect(Collectors.toList());
    }

    /**
     * 특정 문서의 임베딩을 InMemoryStore에서 제거
     * (InMemoryStore는 직접 제거가 어려우므로 전체 재구축)
     */
    public void removeDocumentFromStore(Long documentId) {
        rebuildStore();
    }

    /**
     * InMemoryStore를 DB 기반으로 전체 재구축
     */
    public void rebuildStore() {
        this.embeddingStore = new InMemoryEmbeddingStore<>();
        loadChunksFromDB();
        log.info("InMemoryStore 재구축 완료");
    }

    /**
     * JSON 형태 임베딩 문자열을 float 배열로 변환
     */
    private float[] parseEmbedding(String embeddingStr) {
        // "[0.012, -0.034, ...]" 형태 파싱
        String cleaned = embeddingStr.replaceAll("[\\[\\]\\s]", "");
        String[] parts = cleaned.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i]);
        }
        return vector;
    }

    /**
     * float 배열을 JSON 문자열로 변환 (DB 저장용)
     */
    public String embeddingToString(float[] vector) {
        return Arrays.toString(vector);
    }
}
