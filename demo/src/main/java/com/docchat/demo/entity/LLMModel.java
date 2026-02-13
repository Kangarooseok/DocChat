package com.docchat.demo.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "llm_model")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LLMModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "model_type", nullable = false, length = 20)
    private ModelType modelType;

    @Column(nullable = false, length = 50)
    private String provider;

    @Column(name = "api_key", length = 500)
    private String apiKey;

    @Column(name = "model_path", length = 500)
    private String modelPath;

    @Column(name = "ollama_model_name", length = 100)
    private String ollamaModelName;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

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
    public LLMModel(String name, ModelType modelType, String provider, String apiKey, String modelPath, String ollamaModelName, Boolean isActive) {
        this.name = name;
        this.modelType = modelType;
        this.provider = provider;
        this.apiKey = apiKey;
        this.modelPath = modelPath;
        this.ollamaModelName = ollamaModelName;
        this.isActive = isActive != null ? isActive : true;
    }

    public void update(String name, ModelType modelType, String provider, String apiKey, String modelPath, Boolean isActive) {
        this.name = name;
        this.modelType = modelType;
        this.provider = provider;
        this.apiKey = apiKey;
        this.modelPath = modelPath;
        this.isActive = isActive;
    }

    public void setOllamaModelName(String ollamaModelName) {
        this.ollamaModelName = ollamaModelName;
    }

    public enum ModelType {
        LOCAL, EXTERNAL
    }
}
