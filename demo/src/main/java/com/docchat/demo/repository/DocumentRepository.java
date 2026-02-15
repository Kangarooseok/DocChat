package com.docchat.demo.repository;

import com.docchat.demo.entity.Document;
import com.docchat.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByUserOrderByCreatedAtDesc(User user);

    /**
     * chunk가 하나도 없는 문서 조회 (처리 실패/중단된 문서)
     */
    @Query("SELECT d FROM Document d WHERE d.id NOT IN (SELECT DISTINCT dc.document.id FROM DocumentChunk dc)")
    List<Document> findDocumentsWithNoChunks();
}
