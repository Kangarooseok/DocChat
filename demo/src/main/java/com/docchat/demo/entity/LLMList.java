package com.docchat.demo.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "llm_list")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LLMList {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "model_type", nullable = false, length = 20)
    private ModelType modelType;

    @Column(name = "model_provider", nullable = false, length = 50)
    private String modelProvider;

    @Column(name = "model_api_key", length = 500)
    private String modelApiKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    @Builder
    public LLMList(String name, ModelType modelType, String modelProvider, String modelApiKey) {
        this.name = name;
        this.modelType = modelType;
        this.modelProvider = modelProvider;
        this.modelApiKey = modelApiKey;
    }

    public void update(String name, ModelType modelType, String modelProvider, String modelApiKey) {
        this.name = name;
        this.modelType = modelType;
        this.modelProvider = modelProvider;
        this.modelApiKey = modelApiKey;
    }

    public enum ModelType {
        LOCAL, EXTERNAL
    }
}
