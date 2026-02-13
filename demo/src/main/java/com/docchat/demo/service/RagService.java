package com.docchat.demo.service;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class RagService {

    private final EmbeddingService embeddingService;

    private static final int TOP_K = 3;
    private static final double MIN_SCORE = 0.5;

    /**
     * 선택된 문서에서 유사 청크를 검색하여 RAG 컨텍스트 구성
     */
    public RagContext retrieveContext(String query, List<Long> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) {
            log.info("선택된 문서가 없어 RAG 비활성화");
            return RagContext.empty();
        }

        log.info("RAG 검색 시작: query='{}', documentIds={}", query, documentIds);

        List<EmbeddingMatch<TextSegment>> matches = embeddingService.search(
                query, documentIds, TOP_K, MIN_SCORE
        );

        if (matches.isEmpty()) {
            log.info("유사 청크를 찾지 못했습니다.");
            return RagContext.empty();
        }

        log.info("RAG 검색 완료: {}개 청크 발견", matches.size());

        List<ChunkReference> references = matches.stream()
                .map(match -> new ChunkReference(
                        match.embedded().text(),
                        match.embedded().metadata().getString("documentId"),
                        match.embedded().metadata().getString("chunkIndex"),
                        match.score()
                ))
                .collect(Collectors.toList());

        return new RagContext(references);
    }

    /**
     * RAG 컨텍스트를 시스템 프롬프트에 결합
     */
    public String buildSystemPrompt(RagContext context) {
        if (context.isEmpty()) {
            return null;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("아래 제공된 문서 내용을 참고하여 사용자의 질문에 답변해주세요.\n");
        sb.append("답변은 제공된 문서 내용에 기반해야 하며, 문서에 없는 내용은 추측하지 마세요.\n");
        sb.append("답변 시 참고한 내용이 있다면 어떤 부분을 참고했는지 간단히 언급해주세요.\n\n");
        sb.append("=== 참고 문서 내용 ===\n\n");

        for (int i = 0; i < context.getReferences().size(); i++) {
            ChunkReference ref = context.getReferences().get(i);
            sb.append(String.format("[참고 %d] (유사도: %.2f)\n", i + 1, ref.getScore()));
            sb.append(ref.getContent());
            sb.append("\n\n");
        }

        sb.append("=== 참고 문서 끝 ===\n");

        return sb.toString();
    }

    /**
     * RAG 검색 결과를 담는 클래스
     */
    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class RagContext {
        private final List<ChunkReference> references;

        public boolean isEmpty() {
            return references == null || references.isEmpty();
        }

        public static RagContext empty() {
            return new RagContext(List.of());
        }
    }

    /**
     * 참조 청크 정보
     */
    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class ChunkReference {
        private final String content;
        private final String documentId;
        private final String chunkIndex;
        private final double score;
    }
}
