package com.docchat.demo.service;

import com.docchat.demo.dto.UserSettingDto;
import com.docchat.demo.entity.User;
import com.docchat.demo.entity.UserSetting;
import com.docchat.demo.repository.UserRepository;
import com.docchat.demo.repository.UserSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserSettingService {

    private final UserSettingRepository userSettingRepository;
    private final UserRepository userRepository;

    public UserSettingDto.UploadSettings getUploadSettings(String username) {
        User user = getUser(username);
        UserSetting setting = userSettingRepository.findByUser(user).orElse(null);

        if (setting == null || setting.getUploadSettings() == null) {
            return UserSettingDto.UploadSettings.builder()
                    .chunkSize(1000)
                    .chunkOverlap(200)
                    .build();
        }

        Map<String, Object> uploadSettings = setting.getUploadSettings();
        return UserSettingDto.UploadSettings.builder()
                .llmId(uploadSettings.get("llmId") != null ?
                        Long.valueOf(uploadSettings.get("llmId").toString()) : null)
                .promptText((String) uploadSettings.get("promptText"))
                .chunkSize(uploadSettings.get("chunkSize") != null ?
                        Integer.valueOf(uploadSettings.get("chunkSize").toString()) : 1000)
                .chunkOverlap(uploadSettings.get("chunkOverlap") != null ?
                        Integer.valueOf(uploadSettings.get("chunkOverlap").toString()) : 200)
                .build();
    }

    @Transactional
    public void saveUploadSettings(String username, UserSettingDto.UploadSettings settings) {
        User user = getUser(username);
        UserSetting userSetting = userSettingRepository.findByUser(user)
                .orElseGet(() -> UserSetting.builder()
                        .user(user)
                        .build());

        Map<String, Object> uploadSettingsMap = new HashMap<>();
        uploadSettingsMap.put("llmId", settings.getLlmId());
        uploadSettingsMap.put("promptText", settings.getPromptText());
        uploadSettingsMap.put("chunkSize", settings.getChunkSize());
        uploadSettingsMap.put("chunkOverlap", settings.getChunkOverlap());

        userSetting.updateUploadSettings(uploadSettingsMap);
        userSettingRepository.save(userSetting);
    }

    /**
     * 특정 LLM 모델 ID를 사용 중인 모든 사용자 설정에서 해당 llmId를 null로 초기화한다.
     * LLM 모델 삭제 시 호출된다.
     */
    @Transactional
    public void clearLlmIdFromAllSettings(Long llmId) {
        List<UserSetting> allSettings = userSettingRepository.findAll();
        for (UserSetting setting : allSettings) {
            if (setting.getUploadSettings() != null) {
                Object storedLlmId = setting.getUploadSettings().get("llmId");
                if (storedLlmId != null && Long.valueOf(storedLlmId.toString()).equals(llmId)) {
                    Map<String, Object> updated = new HashMap<>(setting.getUploadSettings());
                    updated.put("llmId", null);
                    setting.updateUploadSettings(updated);
                    userSettingRepository.save(setting);
                }
            }
        }
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다: " + username));
    }
}
