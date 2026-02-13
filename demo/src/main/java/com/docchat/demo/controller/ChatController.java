package com.docchat.demo.controller;

import com.docchat.demo.dto.ChatDto;
import com.docchat.demo.dto.ChatSessionDto;
import com.docchat.demo.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    public ResponseEntity<ChatDto.Response> chat(
            Principal principal,
            @Valid @RequestBody ChatDto.Request request) {

        ChatDto.Response response = chatService.chat(principal.getName(), request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/history")
    public ResponseEntity<List<ChatDto.Response>> getChatHistory(
            Principal principal) {

        List<ChatDto.Response> history = chatService.getChatHistory(principal.getName());
        return ResponseEntity.ok(history);
    }

    @GetMapping("/current-model")
    public ResponseEntity<Map<String, String>> getCurrentModel(
            Principal principal) {
        String modelName = chatService.getCurrentModelName(principal.getName());
        return ResponseEntity.ok(Map.of(
                "name", modelName != null ? modelName : "",
                "display", modelName != null ? modelName : "모델 미설정"
        ));
    }

    // ========== 세션 API ==========

    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSessionDto.SessionResponse>> getSessionList(
            Principal principal) {
        return ResponseEntity.ok(chatService.getSessionList(principal.getName()));
    }

    @GetMapping("/sessions/{id}/messages")
    public ResponseEntity<List<ChatDto.Response>> getSessionMessages(
            Principal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(chatService.getSessionMessages(principal.getName(), id));
    }

    @GetMapping("/sessions/search")
    public ResponseEntity<List<ChatSessionDto.SearchResult>> searchSessions(
            Principal principal,
            @RequestParam("q") String keyword) {
        return ResponseEntity.ok(chatService.searchSessions(principal.getName(), keyword));
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> deleteSession(
            Principal principal,
            @PathVariable Long id) {
        chatService.deleteSession(principal.getName(), id);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/sessions/{id}/pin")
    public ResponseEntity<Void> togglePinSession(
            Principal principal,
            @PathVariable Long id) {
        chatService.togglePinSession(principal.getName(), id);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/sessions/{id}/title")
    public ResponseEntity<Void> renameSession(
            Principal principal,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        chatService.renameSession(principal.getName(), id, body.get("title"));
        return ResponseEntity.ok().build();
    }
}
