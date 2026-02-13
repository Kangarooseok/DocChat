package com.docchat.demo.service;

import com.docchat.demo.dto.LLMModelRequest;
import com.docchat.demo.dto.LLMModelResponse;
import com.docchat.demo.entity.LLMModel;
import com.docchat.demo.repository.LLMModelRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class LLMModelService {

    private final LLMModelRepository llmModelRepository;
    private final OllamaService ollamaService;
    private final UserSettingService userSettingService;

    public List<LLMModelResponse> findAll() {
        return llmModelRepository.findAll().stream()
                .map(LLMModelResponse::from)
                .toList();
    }

    public LLMModelResponse findById(Long id) {
        LLMModel llmModel = llmModelRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("LLM 모델을 찾을 수 없습니다. ID: " + id));
        return LLMModelResponse.from(llmModel);
    }

    @Transactional
    public LLMModelResponse create(LLMModelRequest request) {
        if (llmModelRepository.existsByName(request.getName())) {
            throw new IllegalArgumentException("이미 존재하는 LLM 모델 이름입니다: " + request.getName());
        }
        LLMModel llmModel = request.toEntity();

        // LOCAL 모델이면 Ollama에 자동 등록
        if (llmModel.getModelType() == LLMModel.ModelType.LOCAL
                && llmModel.getModelPath() != null && !llmModel.getModelPath().isEmpty()) {
            registerWithOllama(llmModel);
        }

        LLMModel saved = llmModelRepository.save(llmModel);
        return LLMModelResponse.from(saved);
    }

    @Transactional
    public LLMModelResponse update(Long id, LLMModelRequest request) {
        LLMModel llmModel = llmModelRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("LLM 모델을 찾을 수 없습니다. ID: " + id));

        llmModelRepository.findByName(request.getName())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("이미 존재하는 LLM 모델 이름입니다: " + request.getName());
                });

        llmModel.update(
                request.getName(),
                request.getModelType(),
                request.getProvider(),
                request.getApiKey(),
                request.getModelPath(),
                request.getIsActive()
        );

        // LOCAL 모델이면 Ollama에 자동 등록
        if (request.getModelType() == LLMModel.ModelType.LOCAL
                && request.getModelPath() != null && !request.getModelPath().isEmpty()) {
            registerWithOllama(llmModel);
        }

        return LLMModelResponse.from(llmModel);
    }

    @Transactional
    public void delete(Long id) {
        LLMModel llmModel = llmModelRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("LLM 모델을 찾을 수 없습니다. ID: " + id));

        // LOCAL 모델이고 Ollama에 등록된 경우 Ollama에서도 삭제
        if (llmModel.getOllamaModelName() != null && !llmModel.getOllamaModelName().isEmpty()) {
            try {
                ollamaService.deleteModel(llmModel.getOllamaModelName());
                log.info("Ollama 모델 삭제 완료: {}", llmModel.getOllamaModelName());
            } catch (Exception e) {
                log.warn("Ollama 모델 삭제 실패 (DB 삭제는 계속 진행): {}", e.getMessage());
            }
        }

        // 해당 모델을 사용 중인 사용자 설정에서 llmId 초기화
        userSettingService.clearLlmIdFromAllSettings(id);

        llmModelRepository.deleteById(id);
    }

    private void registerWithOllama(LLMModel llmModel) {
        try {
            String ollamaName = ollamaService.ensureModelRegistered(llmModel.getModelPath());
            if (ollamaName != null) {
                llmModel.setOllamaModelName(ollamaName);
                log.info("Ollama 모델 자동 등록 완료: {} → {}", llmModel.getName(), ollamaName);
            } else {
                log.warn("Ollama 모델 자동 등록 실패: {}", llmModel.getModelPath());
            }
        } catch (Exception e) {
            log.error("Ollama 모델 등록 중 오류 (저장은 계속): {}", e.getMessage());
            // 등록 실패해도 모델 저장은 진행
        }
    }
}
