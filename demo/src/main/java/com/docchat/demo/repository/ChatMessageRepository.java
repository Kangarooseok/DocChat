package com.docchat.demo.repository;

import com.docchat.demo.entity.ChatMessage;
import com.docchat.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByUserOrderByCreatedAtDesc(User user);

    List<ChatMessage> findTop20ByUserOrderByCreatedAtDesc(User user);

    // 세션별 메시지 조회 (시간순)
    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(Long sessionId);

    // 세션의 첫 번째 메시지 (세션 제목 자동 생성용)
    Optional<ChatMessage> findFirstBySessionIdOrderByCreatedAtAsc(Long sessionId);

    // 세션의 마지막 메시지 (미리보기용)
    Optional<ChatMessage> findFirstBySessionIdOrderByCreatedAtDesc(Long sessionId);

    // 세션의 메시지 개수
    long countBySessionId(Long sessionId);

    // 대화 내용 검색 (사용자의 메시지 중 키워드 포함)
    @Query("SELECT m FROM ChatMessage m WHERE m.user = :user AND m.sessionId IS NOT NULL " +
           "AND (LOWER(m.reqContent) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(m.resContent) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY m.createdAt DESC")
    List<ChatMessage> searchByUserAndKeyword(@Param("user") User user, @Param("keyword") String keyword);
}
