package com.docchat.demo.service;

import com.docchat.demo.entity.LLMModel;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class LLMService {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String ANTHROPIC_API_URL = "https://api.anthropic.com/v1/messages";
    private static final String OLLAMA_API_URL = "http://localhost:11434/api/chat";

    private final ObjectMapper objectMapper;

    /**
     * LLM API 호출 결과를 담는 내부 클래스
     */
    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class ChatResult {
        private final boolean success;
        private final String response;
        private final String errorModel;    // 오류 발생 시 모델명 (예: "ChatGPT", "Claude")
        private final int errorCode;        // HTTP 상태 코드 (예: 400, 401, 429)
        private final String errorCause;    // 사용자 친화적 원인 설명

        public static ChatResult ok(String response) {
            return new ChatResult(true, response, null, 0, null);
        }

        public static ChatResult error(String model, int code, String cause) {
            return new ChatResult(false, null, model, code, cause);
        }
    }

    public ChatResult chat(LLMModel llmModel, String userMessage, String systemPrompt) {
        // LOCAL 모델인 경우 로컬 엔진으로 라우팅
        if (llmModel.getModelType() == LLMModel.ModelType.LOCAL) {
            return chatWithLocal(llmModel, userMessage, systemPrompt);
        }

        // EXTERNAL 모델인 경우 제공자별 분기
        String provider = llmModel.getProvider().toLowerCase();
        if (provider.contains("anthropic") || provider.contains("claude")) {
            return chatWithClaude(llmModel, userMessage, systemPrompt);
        } else {
            return chatWithOpenAI(llmModel, userMessage, systemPrompt);
        }
    }

    private String getDisplayModelName(LLMModel llmModel) {
        // 사용자가 LLM 모델 관리 페이지에서 등록한 이름을 그대로 사용
        return llmModel.getName();
    }

    private String getErrorCause(int statusCode, String provider, String responseBody) {
        // API 응답 본문에서 에러 메시지 추출 시도
        String apiMessage = parseApiErrorMessage(responseBody);

        switch (statusCode) {
            case 400:
                if (provider.contains("anthropic") || provider.contains("claude")) {
                    return "Anthropic 계정에 크레딧 충전 필요" + (apiMessage != null ? " (" + apiMessage + ")" : "");
                }
                return "잘못된 요청입니다" + (apiMessage != null ? " (" + apiMessage + ")" : "");
            case 401:
                if (provider.contains("openai") || provider.contains("gpt")) {
                    return "OpenAI API 키가 잘못되었거나 계정 결제 정보 필요";
                }
                return "API 키가 유효하지 않습니다. 설정에서 API 키를 확인해주세요";
            case 403:
                return "API 접근 권한이 없습니다. API 키 권한을 확인해주세요";
            case 404:
                return "요청한 모델을 찾을 수 없습니다. 모델명을 확인해주세요 (" + llmModelNameForLog(provider) + ")";
            case 408:
                return "API 요청 시간이 초과되었습니다. 잠시 후 다시 시도해주세요";
            case 429:
                return "API 요청 한도를 초과했습니다. 잠시 후 다시 시도하거나 요금제를 확인해주세요";
            case 500:
                return llmModelNameForLog(provider) + " 서버 내부 오류가 발생했습니다. 잠시 후 다시 시도해주세요";
            case 502:
                return llmModelNameForLog(provider) + " 서버가 응답하지 않습니다 (Bad Gateway)";
            case 503:
                return llmModelNameForLog(provider) + " 서비스가 일시적으로 이용 불가합니다. 잠시 후 다시 시도해주세요";
            case 529:
                return "Anthropic API가 과부하 상태입니다. 잠시 후 다시 시도해주세요";
            default:
                return "알 수 없는 오류가 발생했습니다 (HTTP " + statusCode + ")" + (apiMessage != null ? " - " + apiMessage : "");
        }
    }

    private String llmModelNameForLog(String provider) {
        if (provider.contains("anthropic") || provider.contains("claude")) return "Anthropic";
        if (provider.contains("openai") || provider.contains("gpt")) return "OpenAI";
        return "LLM";
    }

    private String parseApiErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isEmpty()) return null;
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            // OpenAI 형식: { "error": { "message": "..." } }
            JsonNode errorMsg = root.path("error").path("message");
            if (!errorMsg.isMissingNode() && !errorMsg.asText().isEmpty()) {
                return errorMsg.asText();
            }
            // Anthropic 형식: { "error": { "message": "..." } }
            JsonNode anthropicMsg = root.path("error").path("message");
            if (!anthropicMsg.isMissingNode() && !anthropicMsg.asText().isEmpty()) {
                return anthropicMsg.asText();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private ChatResult chatWithOpenAI(LLMModel llmModel, String userMessage, String systemPrompt) {
        String modelName = getDisplayModelName(llmModel);
        try {
            RestTemplate restTemplate = new RestTemplate();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(llmModel.getApiKey());

            List<Map<String, String>> messages = new ArrayList<>();

            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                Map<String, String> systemMessage = new HashMap<>();
                systemMessage.put("role", "system");
                systemMessage.put("content", systemPrompt);
                messages.add(systemMessage);
            }

            Map<String, String> userMessageMap = new HashMap<>();
            userMessageMap.put("role", "user");
            userMessageMap.put("content", userMessage);
            messages.add(userMessageMap);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", llmModel.getName());
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", 2000);
            requestBody.put("temperature", 0.7);

            String jsonBody = objectMapper.writeValueAsString(requestBody);
            HttpEntity<String> entity = new HttpEntity<>(jsonBody, headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    OPENAI_API_URL,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode choices = root.path("choices");
                if (choices.isArray() && !choices.isEmpty()) {
                    return ChatResult.ok(choices.get(0).path("message").path("content").asText());
                }
            }

            return ChatResult.error(modelName, 0, "응답을 받지 못했습니다");

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            int statusCode = e.getStatusCode().value();
            String cause = getErrorCause(statusCode, llmModel.getProvider().toLowerCase(), e.getResponseBodyAsString());
            log.error("OpenAI API 호출 실패 [HTTP {}]: {}", statusCode, e.getMessage());
            return ChatResult.error(modelName, statusCode, cause);
        } catch (ResourceAccessException e) {
            log.error("OpenAI API 연결 실패: {}", e.getMessage());
            return ChatResult.error(modelName, 0, "OpenAI 서버에 연결할 수 없습니다. 네트워크 연결을 확인해주세요");
        } catch (Exception e) {
            log.error("OpenAI API 호출 실패: {}", e.getMessage(), e);
            return ChatResult.error(modelName, 0, "예기치 않은 오류: " + e.getMessage());
        }
    }

    private ChatResult chatWithClaude(LLMModel llmModel, String userMessage, String systemPrompt) {
        String modelName = getDisplayModelName(llmModel);
        try {
            RestTemplate restTemplate = new RestTemplate();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-api-key", llmModel.getApiKey());
            headers.set("anthropic-version", "2023-06-01");

            List<Map<String, String>> messages = new ArrayList<>();

            Map<String, String> userMessageMap = new HashMap<>();
            userMessageMap.put("role", "user");
            userMessageMap.put("content", userMessage);
            messages.add(userMessageMap);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", getClaudeModelName(llmModel.getName()));
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", 2000);

            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                requestBody.put("system", systemPrompt);
            }

            String jsonBody = objectMapper.writeValueAsString(requestBody);
            log.debug("Claude API Request: {}", jsonBody);

            HttpEntity<String> entity = new HttpEntity<>(jsonBody, headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    ANTHROPIC_API_URL,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode content = root.path("content");
                if (content.isArray() && !content.isEmpty()) {
                    return ChatResult.ok(content.get(0).path("text").asText());
                }
            }

            return ChatResult.error(modelName, 0, "응답을 받지 못했습니다");

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            int statusCode = e.getStatusCode().value();
            String cause = getErrorCause(statusCode, llmModel.getProvider().toLowerCase(), e.getResponseBodyAsString());
            log.error("Claude API 호출 실패 [HTTP {}]: {}", statusCode, e.getMessage());
            return ChatResult.error(modelName, statusCode, cause);
        } catch (ResourceAccessException e) {
            log.error("Claude API 연결 실패: {}", e.getMessage());
            return ChatResult.error(modelName, 0, "Anthropic 서버에 연결할 수 없습니다. 네트워크 연결을 확인해주세요");
        } catch (Exception e) {
            log.error("Claude API 호출 실패: {}", e.getMessage(), e);
            return ChatResult.error(modelName, 0, "예기치 않은 오류: " + e.getMessage());
        }
    }

    /**
     * 로컬 모델 호출 (Ollama, LLaMA.cpp 등)
     * Ollama: http://localhost:11434/api/chat (OpenAI 호환 API도 지원)
     * LLaMA.cpp: http://localhost:8080/v1/chat/completions (OpenAI 호환)
     */
    private ChatResult chatWithLocal(LLMModel llmModel, String userMessage, String systemPrompt) {
        String modelName = getDisplayModelName(llmModel);
        String provider = llmModel.getProvider().toLowerCase();

        if (provider.contains("ollama")) {
            return chatWithOllama(llmModel, userMessage, systemPrompt);
        } else if (provider.contains("llama") || provider.contains("cpp")) {
            return chatWithLlamaCpp(llmModel, userMessage, systemPrompt);
        } else {
            // 기본: Ollama로 시도
            return chatWithOllama(llmModel, userMessage, systemPrompt);
        }
    }

    private ChatResult chatWithOllama(LLMModel llmModel, String userMessage, String systemPrompt) {
        String modelName = getDisplayModelName(llmModel);
        try {
            // 로컬 모델은 응답 시간이 길 수 있으므로 타임아웃을 넉넉하게 설정 (10분)
            var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(10000);  // 연결 타임아웃 10초
            factory.setReadTimeout(600000);     // 읽기 타임아웃 10분
            RestTemplate restTemplate = new RestTemplate(factory);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            List<Map<String, String>> messages = new ArrayList<>();

            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                Map<String, String> systemMessage = new HashMap<>();
                systemMessage.put("role", "system");
                systemMessage.put("content", systemPrompt);
                messages.add(systemMessage);
            }

            Map<String, String> userMessageMap = new HashMap<>();
            userMessageMap.put("role", "user");
            userMessageMap.put("content", userMessage);
            messages.add(userMessageMap);

            Map<String, Object> requestBody = new HashMap<>();
            // Ollama에 등록된 모델 이름 사용 (ollamaModelName이 없으면 name으로 폴백)
            String ollamaName = (llmModel.getOllamaModelName() != null && !llmModel.getOllamaModelName().isEmpty())
                    ? llmModel.getOllamaModelName()
                    : llmModel.getName();
            log.info("Ollama 모델 호출: {} (display: {})", ollamaName, modelName);
            requestBody.put("model", ollamaName);
            requestBody.put("messages", messages);
            requestBody.put("stream", false);  // 스트리밍 비활성화

            // 모델 경로가 있으면 옵션에 포함 (Ollama에서 커스텀 모델 파일 사용 시)
            if (llmModel.getModelPath() != null && !llmModel.getModelPath().isEmpty()) {
                Map<String, Object> options = new HashMap<>();
                options.put("num_predict", 1024);
                requestBody.put("options", options);
            }

            String jsonBody = objectMapper.writeValueAsString(requestBody);
            log.debug("Ollama API Request: {}", jsonBody);

            HttpEntity<String> entity = new HttpEntity<>(jsonBody, headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    OLLAMA_API_URL,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode message = root.path("message");
                if (!message.isMissingNode()) {
                    String content = message.path("content").asText();
                    if (content != null && !content.isEmpty()) {
                        return ChatResult.ok(content);
                    }
                }
            }

            return ChatResult.error(modelName, 0, "Ollama로부터 응답을 받지 못했습니다");

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            int statusCode = e.getStatusCode().value();
            String cause = getLocalErrorCause(statusCode, "Ollama", e.getResponseBodyAsString());
            log.error("Ollama API 호출 실패 [HTTP {}]: {}", statusCode, e.getMessage());
            return ChatResult.error(modelName, statusCode, cause);
        } catch (ResourceAccessException e) {
            log.error("Ollama 연결 실패: {}", e.getMessage());
            return ChatResult.error(modelName, 0, "Ollama 서버에 연결할 수 없습니다. Ollama가 실행 중인지 확인해주세요 (ollama serve)");
        } catch (Exception e) {
            log.error("Ollama API 호출 실패: {}", e.getMessage(), e);
            return ChatResult.error(modelName, 0, "로컬 모델 실행 오류: " + e.getMessage());
        }
    }

    private ChatResult chatWithLlamaCpp(LLMModel llmModel, String userMessage, String systemPrompt) {
        String modelName = getDisplayModelName(llmModel);
        try {
            // LLaMA.cpp server는 OpenAI 호환 API를 제공
            String llamaCppUrl = "http://localhost:8080/v1/chat/completions";

            RestTemplate restTemplate = new RestTemplate();

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            List<Map<String, String>> messages = new ArrayList<>();

            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                Map<String, String> systemMessage = new HashMap<>();
                systemMessage.put("role", "system");
                systemMessage.put("content", systemPrompt);
                messages.add(systemMessage);
            }

            Map<String, String> userMessageMap = new HashMap<>();
            userMessageMap.put("role", "user");
            userMessageMap.put("content", userMessage);
            messages.add(userMessageMap);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", 2000);
            requestBody.put("temperature", 0.7);

            String jsonBody = objectMapper.writeValueAsString(requestBody);
            HttpEntity<String> entity = new HttpEntity<>(jsonBody, headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    llamaCppUrl,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode choices = root.path("choices");
                if (choices.isArray() && !choices.isEmpty()) {
                    return ChatResult.ok(choices.get(0).path("message").path("content").asText());
                }
            }

            return ChatResult.error(modelName, 0, "LLaMA.cpp로부터 응답을 받지 못했습니다");

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            int statusCode = e.getStatusCode().value();
            String cause = getLocalErrorCause(statusCode, "LLaMA.cpp", e.getResponseBodyAsString());
            log.error("LLaMA.cpp API 호출 실패 [HTTP {}]: {}", statusCode, e.getMessage());
            return ChatResult.error(modelName, statusCode, cause);
        } catch (ResourceAccessException e) {
            log.error("LLaMA.cpp 서버 연결 실패: {}", e.getMessage());
            return ChatResult.error(modelName, 0, "LLaMA.cpp 서버에 연결할 수 없습니다. 서버가 실행 중인지 확인해주세요");
        } catch (Exception e) {
            log.error("LLaMA.cpp API 호출 실패: {}", e.getMessage(), e);
            return ChatResult.error(modelName, 0, "로컬 모델 실행 오류: " + e.getMessage());
        }
    }

    private String getLocalErrorCause(int statusCode, String engine, String responseBody) {
        String apiMessage = parseApiErrorMessage(responseBody);
        switch (statusCode) {
            case 400:
                return engine + " 요청이 잘못되었습니다" + (apiMessage != null ? " (" + apiMessage + ")" : "");
            case 404:
                return "모델을 찾을 수 없습니다. " + engine + "에 해당 모델이 설치되어 있는지 확인해주세요";
            case 500:
                return engine + " 서버 내부 오류가 발생했습니다" + (apiMessage != null ? " (" + apiMessage + ")" : "");
            default:
                return engine + " 오류 (HTTP " + statusCode + ")" + (apiMessage != null ? " - " + apiMessage : "");
        }
    }

    private String getClaudeModelName(String name) {
        String lowerName = name.toLowerCase();
        if (lowerName.contains("opus")) {
            return "claude-3-opus-20240229";
        } else if (lowerName.contains("sonnet")) {
            return "claude-3-5-sonnet-20241022";
        } else if (lowerName.contains("haiku")) {
            return "claude-3-haiku-20240307";
        }
        // 기본값: 입력된 이름 그대로 사용
        return name;
    }
}
