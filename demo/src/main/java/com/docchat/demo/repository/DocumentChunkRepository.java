package com.docchat.demo.repository;

import com.docchat.demo.entity.Document;
import com.docchat.demo.entity.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {

    List<DocumentChunk> findByDocument(Document document);

    List<DocumentChunk> findByDocumentId(Long documentId);

    List<DocumentChunk> findByDocumentIdIn(List<Long> documentIds);

    void deleteByDocument(Document document);

    void deleteByDocumentId(Long documentId);
}
