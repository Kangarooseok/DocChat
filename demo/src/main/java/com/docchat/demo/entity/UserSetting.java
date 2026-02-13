package com.docchat.demo.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "user_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "upload_settings", columnDefinition = "JSON")
    private Map<String, Object> uploadSettings;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ask_settings", columnDefinition = "JSON")
    private Map<String, Object> askSettings;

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
    public UserSetting(User user, Map<String, Object> uploadSettings, Map<String, Object> askSettings) {
        this.user = user;
        this.uploadSettings = uploadSettings;
        this.askSettings = askSettings;
    }

    public void updateUploadSettings(Map<String, Object> uploadSettings) {
        this.uploadSettings = uploadSettings;
    }

    public void updateAskSettings(Map<String, Object> askSettings) {
        this.askSettings = askSettings;
    }
}
