package com.docchat.demo.service;

import com.docchat.demo.dto.LLMListDto;
import com.docchat.demo.entity.LLMList;
import com.docchat.demo.repository.LLMListRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LLMListService {

    private final LLMListRepository llmListRepository;

    public List<LLMListDto.Response> findAll() {
        return llmListRepository.findAll().stream()
                .map(LLMListDto.Response::from)
                .toList();
    }

    public LLMListDto.Response findById(Long id) {
        LLMList llmList = llmListRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("LLM을 찾을 수 없습니다. ID: " + id));
        return LLMListDto.Response.from(llmList);
    }

    public List<LLMListDto.Response> findByModelType(LLMList.ModelType modelType) {
        return llmListRepository.findByModelType(modelType).stream()
                .map(LLMListDto.Response::from)
                .toList();
    }

    @Transactional
    public LLMListDto.Response create(LLMListDto.CreateRequest request) {
        if (llmListRepository.existsByName(request.getName())) {
            throw new IllegalArgumentException("이미 존재하는 LLM 이름입니다: " + request.getName());
        }
        LLMList llmList = request.toEntity();
        LLMList saved = llmListRepository.save(llmList);
        return LLMListDto.Response.from(saved);
    }

    @Transactional
    public LLMListDto.Response update(Long id, LLMListDto.UpdateRequest request) {
        LLMList llmList = llmListRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("LLM을 찾을 수 없습니다. ID: " + id));

        llmListRepository.findByName(request.getName())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("이미 존재하는 LLM 이름입니다: " + request.getName());
                });

        llmList.update(
                request.getName(),
                request.getModelType(),
                request.getModelProvider(),
                request.getModelApiKey()
        );

        return LLMListDto.Response.from(llmList);
    }

    @Transactional
    public void delete(Long id) {
        if (!llmListRepository.existsById(id)) {
            throw new IllegalArgumentException("LLM을 찾을 수 없습니다. ID: " + id);
        }
        llmListRepository.deleteById(id);
    }
}
