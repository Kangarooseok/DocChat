package com.docchat.demo.service;

import com.docchat.demo.dto.ChatDto;
import com.docchat.demo.dto.ChatSessionDto;
import com.docchat.demo.entity.ChatMessage;
import com.docchat.demo.entity.ChatSession;
import com.docchat.demo.entity.LLMModel;
import com.docchat.demo.entity.User;
import com.docchat.demo.entity.UserSetting;
import com.docchat.demo.repository.ChatMessageRepository;
import com.docchat.demo.repository.ChatSessionRepository;
import com.docchat.demo.repository.LLMModelRepository;
import com.docchat.demo.repository.UserRepository;
import com.docchat.demo.repository.UserSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final UserRepository userRepository;
    private final UserSettingRepository userSettingRepository;
    private final LLMModelRepository llmModelRepository;
    private final LLMService llmService;
    private final RagService ragService;

    @Transactional
    public ChatDto.Response chat(String username, ChatDto.Request request) {
        User user = getUser(username);
        LLMModel llmModel = getSelectedLLM(user);

        if (llmModel == null) {
            return ChatDto.Response.builder()
                    .message(request.getMessage())
                    .response("LLM이 설정되지 않았습니다. 설정에서 LLM을 선택해주세요.")
                    .error(true)
                    .errorModel("-")
                    .errorCode(0)
                    .errorCause("LLM이 설정되지 않았습니다. 설정에서 LLM을 선택해주세요.")
                    .build();
        }

        if (llmModel.getModelType() == LLMModel.ModelType.EXTERNAL
                && (llmModel.getApiKey() == null || llmModel.getApiKey().isEmpty())) {
            return ChatDto.Response.builder()
                    .message(request.getMessage())
                    .response("API 키가 설정되지 않았습니다. 모델 관리에서 API 키를 입력해주세요.")
                    .error(true)
                    .errorModel(llmModel.getName())
                    .errorCode(401)
                    .errorCause("API 키가 설정되지 않았습니다. 모델 관리에서 API 키를 입력해주세요.")
                    .build();
        }

        // 세션 처리: sessionId가 없으면 새 세션 자동 생성
        Long sessionId = request.getSessionId();
        if (sessionId == null) {
            String title = generateSessionTitle(request.getMessage());
            ChatSession session = ChatSession.builder()
                    .user(user)
                    .title(title)
                    .build();
            chatSessionRepository.save(session);
            sessionId = session.getId();
        } else {
            // 기존 세션 updatedAt 갱신
            chatSessionRepository.findById(sessionId).ifPresent(ChatSession::touch);
        }

        // RAG: 선택된 문서에서 관련 컨텍스트 검색
        RagService.RagContext ragContext = ragService.retrieveContext(
                request.getMessage(),
                request.getDocumentIds()
        );

        String systemPrompt = ragService.buildSystemPrompt(ragContext);

        List<ChatDto.ReferenceChunk> references = null;
        if (!ragContext.isEmpty()) {
            references = ragContext.getReferences().stream()
                    .map(ref -> ChatDto.ReferenceChunk.builder()
                            .content(ref.getContent())
                            .documentId(ref.getDocumentId())
                            .chunkIndex(ref.getChunkIndex())
                            .score(ref.getScore())
                            .build())
                    .collect(Collectors.toList());
        }

        // 채팅 메시지 저장
        ChatMessage chatMessage = ChatMessage.builder()
                .user(user)
                .reqContent(request.getMessage())
                .llmId(llmModel.getId())
                .sessionId(sessionId)
                .build();
        chatMessageRepository.save(chatMessage);

        // LLM API 호출
        LLMService.ChatResult chatResult = llmService.chat(llmModel, request.getMessage(), systemPrompt);

        if (!chatResult.isSuccess()) {
            String errorResponse = String.format("[오류] %s (HTTP %d): %s",
                    chatResult.getErrorModel(), chatResult.getErrorCode(), chatResult.getErrorCause());
            chatMessage.updateResponse(errorResponse);

            return ChatDto.Response.builder()
                    .id(chatMessage.getId())
                    .sessionId(sessionId)
                    .message(request.getMessage())
                    .response(errorResponse)
                    .llmName(llmModel.getName())
                    .createdAt(chatMessage.getCreatedAt())
                    .error(true)
                    .errorModel(chatResult.getErrorModel())
                    .errorCode(chatResult.getErrorCode())
                    .errorCause(chatResult.getErrorCause())
                    .build();
        }

        chatMessage.updateResponse(chatResult.getResponse());

        return ChatDto.Response.builder()
                .id(chatMessage.getId())
                .sessionId(sessionId)
                .message(request.getMessage())
                .response(chatResult.getResponse())
                .llmName(llmModel.getName())
                .createdAt(chatMessage.getCreatedAt())
                .error(false)
                .references(references)
                .build();
    }

    // ========== 세션 관리 ==========

    public List<ChatSessionDto.SessionResponse> getSessionList(String username) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return List.of();

        List<ChatSession> sessions = chatSessionRepository.findByUserOrderByPinnedDescUpdatedAtDesc(user);

        return sessions.stream().map(session -> {
            String lastMessage = chatMessageRepository
                    .findFirstBySessionIdOrderByCreatedAtDesc(session.getId())
                    .map(ChatMessage::getReqContent)
                    .orElse("");
            long messageCount = chatMessageRepository.countBySessionId(session.getId());

            return ChatSessionDto.SessionResponse.builder()
                    .id(session.getId())
                    .title(session.getTitle())
                    .lastMessage(lastMessage.length() > 50 ? lastMessage.substring(0, 50) + "..." : lastMessage)
                    .createdAt(session.getCreatedAt())
                    .updatedAt(session.getUpdatedAt())
                    .messageCount(messageCount)
                    .pinned(session.isPinned())
                    .build();
        }).collect(Collectors.toList());
    }

    public List<ChatDto.Response> getSessionMessages(String username, Long sessionId) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return List.of();

        // 세션이 해당 유저의 것인지 확인
        ChatSession session = chatSessionRepository.findById(sessionId).orElse(null);
        if (session == null || !session.getUser().getId().equals(user.getId())) {
            return List.of();
        }

        return chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId)
                .stream()
                .map(msg -> ChatDto.Response.builder()
                        .id(msg.getId())
                        .sessionId(sessionId)
                        .message(msg.getReqContent())
                        .response(msg.getResContent())
                        .createdAt(msg.getCreatedAt())
                        .build())
                .toList();
    }

    public List<ChatSessionDto.SearchResult> searchSessions(String username, String keyword) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || keyword == null || keyword.trim().isEmpty()) return List.of();

        // 1. 세션 제목 검색
        List<ChatSession> titleMatches = chatSessionRepository
                .findByUserAndTitleContainingIgnoreCaseOrderByUpdatedAtDesc(user, keyword.trim());

        // 2. 대화 내용 검색
        List<ChatMessage> contentMatches = chatMessageRepository
                .searchByUserAndKeyword(user, keyword.trim());

        // 결과를 합쳐서 세션별로 그룹핑, 중복 제거
        Map<Long, ChatSessionDto.SearchResult> resultMap = new LinkedHashMap<>();

        // 제목 매치 우선 추가
        for (ChatSession session : titleMatches) {
            String lastMsg = chatMessageRepository
                    .findFirstBySessionIdOrderByCreatedAtDesc(session.getId())
                    .map(ChatMessage::getReqContent)
                    .orElse("");
            resultMap.put(session.getId(), ChatSessionDto.SearchResult.builder()
                    .sessionId(session.getId())
                    .sessionTitle(session.getTitle())
                    .matchedMessage(lastMsg.length() > 60 ? lastMsg.substring(0, 60) + "..." : lastMsg)
                    .createdAt(session.getUpdatedAt())
                    .build());
        }

        // 내용 매치 추가 (중복 세션은 건너뜀)
        for (ChatMessage msg : contentMatches) {
            if (msg.getSessionId() != null && !resultMap.containsKey(msg.getSessionId())) {
                ChatSession session = chatSessionRepository.findById(msg.getSessionId()).orElse(null);
                if (session != null) {
                    String matched = msg.getReqContent();
                    resultMap.put(msg.getSessionId(), ChatSessionDto.SearchResult.builder()
                            .sessionId(msg.getSessionId())
                            .sessionTitle(session.getTitle())
                            .matchedMessage(matched.length() > 60 ? matched.substring(0, 60) + "..." : matched)
                            .createdAt(msg.getCreatedAt())
                            .build());
                }
            }
        }

        return new ArrayList<>(resultMap.values());
    }

    @Transactional
    public void deleteSession(String username, Long sessionId) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return;

        ChatSession session = chatSessionRepository.findById(sessionId).orElse(null);
        if (session == null || !session.getUser().getId().equals(user.getId())) return;

        // 세션의 메시지 먼저 삭제
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        chatMessageRepository.deleteAll(messages);

        // 세션 삭제
        chatSessionRepository.delete(session);
    }

    @Transactional
    public void togglePinSession(String username, Long sessionId) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return;

        ChatSession session = chatSessionRepository.findById(sessionId).orElse(null);
        if (session == null || !session.getUser().getId().equals(user.getId())) return;

        session.togglePin();
    }

    @Transactional
    public void renameSession(String username, Long sessionId, String newTitle) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return;

        ChatSession session = chatSessionRepository.findById(sessionId).orElse(null);
        if (session == null || !session.getUser().getId().equals(user.getId())) return;

        session.updateTitle(newTitle);
    }

    // ========== 기존 메서드 ==========

    public List<ChatDto.Response> getChatHistory(String username) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return List.of();

        return chatMessageRepository.findTop20ByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(msg -> ChatDto.Response.builder()
                        .id(msg.getId())
                        .message(msg.getReqContent())
                        .response(msg.getResContent())
                        .createdAt(msg.getCreatedAt())
                        .build())
                .toList();
    }

    public String getCurrentModelName(String username) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return null;
        LLMModel llmModel = getSelectedLLM(user);
        return llmModel != null ? llmModel.getName() : null;
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("사용자를 찾을 수 없습니다: " + username));
    }

    private LLMModel getSelectedLLM(User user) {
        UserSetting setting = userSettingRepository.findByUser(user).orElse(null);

        if (setting != null && setting.getUploadSettings() != null) {
            Map<String, Object> uploadSettings = setting.getUploadSettings();
            Object llmIdObj = uploadSettings.get("llmId");
            if (llmIdObj != null) {
                Long llmId = Long.valueOf(llmIdObj.toString());
                return llmModelRepository.findById(llmId).orElse(null);
            }
        }

        return llmModelRepository.findByIsActive(true).stream().findFirst().orElse(null);
    }

    private String generateSessionTitle(String firstMessage) {
        if (firstMessage == null || firstMessage.isEmpty()) return "새 대화";
        String title = firstMessage.replaceAll("\\s+", " ").trim();
        return title.length() > 30 ? title.substring(0, 30) + "..." : title;
    }
}
