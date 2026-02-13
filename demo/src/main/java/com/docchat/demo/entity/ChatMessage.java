package com.docchat.demo.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "chat_messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "req_content", columnDefinition = "TEXT", nullable = false)
    private String reqContent;

    @Column(name = "res_content", columnDefinition = "TEXT")
    private String resContent;

    @Column(name = "llm_id")
    private Long llmId;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @Builder
    public ChatMessage(User user, String reqContent, String resContent, Long llmId, Long sessionId) {
        this.user = user;
        this.reqContent = reqContent;
        this.resContent = resContent;
        this.llmId = llmId;
        this.sessionId = sessionId;
    }

    public void updateResponse(String resContent) {
        this.resContent = resContent;
    }
}
