package com.docchat.demo.service;

import com.docchat.demo.dto.DocumentDto;
import com.docchat.demo.entity.Document;
import com.docchat.demo.entity.User;
import com.docchat.demo.repository.DocumentChunkRepository;
import com.docchat.demo.repository.DocumentRepository;
import com.docchat.demo.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final UserRepository userRepository;
    private final DocumentRagPipelineService ragPipelineService;
    private final EmbeddingService embeddingService;

    // 기본 청크 설정값
    private static final int DEFAULT_CHUNK_SIZE = 1000;
    private static final int DEFAULT_CHUNK_OVERLAP = 200;

    /**
     * 문서 업로드: 파일 저장 + DB 저장 + 텍스트 추출 + 청킹 + 임베딩
     */
    @Transactional
    public DocumentDto uploadDocument(MultipartFile file, String username) throws IOException {
        User user = getUser(username);

        // 저장 디렉토리: ./media/Document/{username}/
        String uploadDir = System.getProperty("user.dir") + "/media/Document/" + username;
        Path dirPath = Paths.get(uploadDir);
        if (!Files.exists(dirPath)) {
            Files.createDirectories(dirPath);
        }

        // UUID 접두사로 파일명 충돌 방지
        String originalFileName = file.getOriginalFilename();
        String savedFileName = UUID.randomUUID().toString() + "_" + originalFileName;
        Path filePath = dirPath.resolve(savedFileName);

        // 파일 저장
        Files.copy(file.getInputStream(), filePath);
        log.info("파일 저장 완료: {}", filePath);

        // DB 저장
        Document document = Document.builder()
                .user(user)
                .file(filePath.toString())
                .chunkSize(DEFAULT_CHUNK_SIZE)
                .chunkOverlap(DEFAULT_CHUNK_OVERLAP)
                .build();
        Document saved = documentRepository.save(document);

        // RAG 전처리 파이프라인 (비동기 - 백그라운드에서 진행)
        ragPipelineService.processDocumentForRagAsync(saved.getId(), filePath.toString());
        log.info("RAG 전처리 비동기 요청 완료: documentId={}", saved.getId());

        return DocumentDto.from(saved);
    }

    /**
     * 문서 삭제: DB 삭제 + 물리 파일 삭제 + 청크 삭제 + 벡터 스토어 갱신
     */
    @Transactional
    public void deleteDocuments(List<Long> documentIds, String username) {
        User user = getUser(username);

        for (Long id : documentIds) {
            Document document = documentRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("문서를 찾을 수 없습니다: " + id));

            // 본인 문서인지 확인
            if (!document.getUser().getId().equals(user.getId())) {
                throw new SecurityException("삭제 권한이 없습니다: " + id);
            }

            // 청크 DB 삭제
            chunkRepository.deleteByDocumentId(id);
            log.info("청크 DB 삭제 완료: documentId={}", id);

            // 물리 파일 삭제
            try {
                Path filePath = Paths.get(document.getFile());
                Files.deleteIfExists(filePath);
                log.info("파일 삭제 완료: {}", filePath);
            } catch (IOException e) {
                log.warn("물리 파일 삭제 실패 (DB는 삭제 진행): {}", e.getMessage());
            }

            // DB 삭제
            documentRepository.delete(document);
            log.info("문서 DB 삭제 완료: id={}", id);
        }

        // InMemoryStore 재구축 (삭제 후)
        embeddingService.removeDocumentFromStore(null);
    }

    /**
     * 사용자의 문서 목록 조회 (최신순)
     */
    @Transactional(readOnly = true)
    public List<DocumentDto> getDocuments(String username) {
        User user = getUser(username);
        List<Document> documents = documentRepository.findByUserOrderByCreatedAtDesc(user);
        return documents.stream()
                .map(doc -> {
                    int chunkCount = chunkRepository.findByDocumentId(doc.getId()).size();
                    return DocumentDto.from(doc, chunkCount);
                })
                .collect(Collectors.toList());
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다: " + username));
    }
}
