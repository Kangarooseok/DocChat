package com.docchat.demo.controller;

import com.docchat.demo.dto.LLMListDto;
import com.docchat.demo.entity.LLMList;
import com.docchat.demo.service.LLMListService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/llm")
@RequiredArgsConstructor
public class LLMListAdminController {

    private final LLMListService llmListService;

    @GetMapping
    public ResponseEntity<List<LLMListDto.Response>> getAll() {
        return ResponseEntity.ok(llmListService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<LLMListDto.Response> getById(@PathVariable Long id) {
        return ResponseEntity.ok(llmListService.findById(id));
    }

    @GetMapping("/type/{modelType}")
    public ResponseEntity<List<LLMListDto.Response>> getByModelType(
            @PathVariable LLMList.ModelType modelType) {
        return ResponseEntity.ok(llmListService.findByModelType(modelType));
    }

    @PostMapping
    public ResponseEntity<LLMListDto.Response> create(
            @Valid @RequestBody LLMListDto.CreateRequest request) {
        LLMListDto.Response response = llmListService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<LLMListDto.Response> update(
            @PathVariable Long id,
            @Valid @RequestBody LLMListDto.UpdateRequest request) {
        return ResponseEntity.ok(llmListService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        llmListService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
