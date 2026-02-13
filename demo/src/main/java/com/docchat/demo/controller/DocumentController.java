package com.docchat.demo.controller;

import com.docchat.demo.dto.DocumentDto;
import com.docchat.demo.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@Slf4j
public class DocumentController {

    private final DocumentService documentService;

    /**
     * 문서 업로드 API
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadDocument(
            @RequestParam("file") MultipartFile file,
            Principal principal) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "파일이 비어 있습니다."));
            }

            String username = principal.getName();
            DocumentDto result = documentService.uploadDocument(file, username);
            log.info("문서 업로드 완료: {} (사용자: {})", result.getFileName(), username);

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("문서 업로드 실패: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "파일 업로드에 실패했습니다: " + e.getMessage()));
        }
    }

    /**
     * 문서 삭제 API
     */
    @DeleteMapping
    public ResponseEntity<?> deleteDocuments(
            @RequestBody Map<String, List<Long>> request,
            Principal principal) {
        try {
            List<Long> ids = request.get("ids");
            if (ids == null || ids.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "삭제할 문서가 없습니다."));
            }

            String username = principal.getName();
            documentService.deleteDocuments(ids, username);
            log.info("문서 삭제 완료: {}건 (사용자: {})", ids.size(), username);

            return ResponseEntity.ok(Map.of("message", ids.size() + "건의 문서가 삭제되었습니다."));
        } catch (Exception e) {
            log.error("문서 삭제 실패: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "문서 삭제에 실패했습니다: " + e.getMessage()));
        }
    }

    /**
     * 문서 목록 조회 API (최신순)
     */
    @GetMapping
    public ResponseEntity<List<DocumentDto>> getDocuments(Principal principal) {
        String username = principal.getName();
        List<DocumentDto> documents = documentService.getDocuments(username);
        return ResponseEntity.ok(documents);
    }
}
