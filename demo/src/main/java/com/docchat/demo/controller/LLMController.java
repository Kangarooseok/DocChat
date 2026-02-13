package com.docchat.demo.controller;

import com.docchat.demo.dto.LLMListDto;
import com.docchat.demo.service.LLMListService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/llm")
@RequiredArgsConstructor
public class LLMController {

    private final LLMListService llmListService;

    @GetMapping
    public ResponseEntity<List<LLMListDto.Response>> getAllLLMs() {
        return ResponseEntity.ok(llmListService.findAll());
    }
}
