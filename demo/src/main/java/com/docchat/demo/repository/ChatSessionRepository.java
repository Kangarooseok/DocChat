package com.docchat.demo.repository;

import com.docchat.demo.entity.ChatSession;
import com.docchat.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {

    List<ChatSession> findByUserOrderByPinnedDescUpdatedAtDesc(User user);

    List<ChatSession> findByUserAndTitleContainingIgnoreCaseOrderByUpdatedAtDesc(User user, String keyword);
}
