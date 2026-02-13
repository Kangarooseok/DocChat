package com.docchat.demo.controller;

import com.docchat.demo.dto.LLMModelRequest;
import com.docchat.demo.dto.LLMModelResponse;
import com.docchat.demo.service.LLMModelService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/llm-models")
@RequiredArgsConstructor
public class LLMModelAdminController {

    private final LLMModelService llmModelService;

    @GetMapping
    public ResponseEntity<List<LLMModelResponse>> getAllLLMModels() {
        return ResponseEntity.ok(llmModelService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<LLMModelResponse> getLLMModelById(@PathVariable Long id) {
        return ResponseEntity.ok(llmModelService.findById(id));
    }

    @PostMapping
    public ResponseEntity<LLMModelResponse> createLLMModel(
            @Valid @RequestBody LLMModelRequest request) {
        LLMModelResponse response = llmModelService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<LLMModelResponse> updateLLMModel(
            @PathVariable Long id,
            @Valid @RequestBody LLMModelRequest request) {
        return ResponseEntity.ok(llmModelService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteLLMModel(@PathVariable Long id) {
        llmModelService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
