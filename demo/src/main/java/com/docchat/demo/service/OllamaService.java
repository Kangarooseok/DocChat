package com.docchat.demo.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Ollama CLI를 통해 GGUF 모델을 자동 등록/관리하는 서비스
 */
@Service
@Slf4j
public class OllamaService {

    /**
     * GGUF 파일 경로에서 Ollama 모델 이름을 생성한다.
     * 예: /Users/mskang/DocChat/gemma-3-4b-it-Q4_1.gguf → gemma-3-4b-it-Q4_1
     */
    public String generateOllamaModelName(String ggufFilePath) {
        if (ggufFilePath == null || ggufFilePath.isEmpty()) return null;
        String fileName = Path.of(ggufFilePath).getFileName().toString();
        // 확장자 제거
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0) {
            fileName = fileName.substring(0, lastDot);
        }
        // Ollama 모델 이름은 소문자, 숫자, 하이픈, 언더스코어만 허용
        return fileName.toLowerCase().replaceAll("[^a-z0-9._-]", "-");
    }

    /**
     * GGUF 파일을 Ollama에 등록한다.
     * @param ggufFilePath GGUF 파일의 절대 경로
     * @param ollamaModelName Ollama에 등록할 모델 이름
     * @return 성공 여부
     */
    public boolean registerModel(String ggufFilePath, String ollamaModelName) {
        try {
            // Modelfile 생성
            Path modelfilePath = Files.createTempFile("Modelfile-", ".tmp");
            Files.writeString(modelfilePath, "FROM " + ggufFilePath + "\n");

            log.info("Ollama 모델 등록 시작: {} (파일: {})", ollamaModelName, ggufFilePath);

            // ollama create 명령 실행
            ProcessBuilder pb = new ProcessBuilder("ollama", "create", ollamaModelName, "-f", modelfilePath.toString());
            pb.redirectErrorStream(true);
            Process process = pb.start();

            // 출력 읽기
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    log.debug("ollama create 출력: {}", line);
                }
            }

            boolean finished = process.waitFor(120, TimeUnit.SECONDS);
            int exitCode = finished ? process.exitValue() : -1;

            // 임시 파일 삭제
            Files.deleteIfExists(modelfilePath);

            if (exitCode == 0) {
                log.info("Ollama 모델 등록 성공: {}", ollamaModelName);
                return true;
            } else {
                log.error("Ollama 모델 등록 실패 (exit={}): {}", exitCode, output);
                return false;
            }

        } catch (Exception e) {
            log.error("Ollama 모델 등록 중 오류: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Ollama에 해당 모델이 이미 등록되어 있는지 확인한다.
     */
    public boolean isModelRegistered(String ollamaModelName) {
        try {
            ProcessBuilder pb = new ProcessBuilder("ollama", "list");
            pb.redirectErrorStream(true);
            Process process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    // ollama list 출력 형식: "gemma-3-4b:latest    abc123    2.6 GB    ..."
                    if (line.startsWith(ollamaModelName + ":") || line.startsWith(ollamaModelName + " ")) {
                        return true;
                    }
                }
            }

            process.waitFor(10, TimeUnit.SECONDS);
            return false;
        } catch (Exception e) {
            log.warn("Ollama 모델 확인 실패: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Ollama에서 모델을 삭제한다.
     * @param ollamaModelName 삭제할 Ollama 모델 이름
     * @return 성공 여부
     */
    public boolean deleteModel(String ollamaModelName) {
        if (ollamaModelName == null || ollamaModelName.isEmpty()) return false;

        try {
            log.info("Ollama 모델 삭제 시작: {}", ollamaModelName);

            ProcessBuilder pb = new ProcessBuilder("ollama", "rm", ollamaModelName);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }

            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            int exitCode = finished ? process.exitValue() : -1;

            if (exitCode == 0) {
                log.info("Ollama 모델 삭제 성공: {}", ollamaModelName);
                return true;
            } else {
                log.warn("Ollama 모델 삭제 실패 (exit={}): {}", exitCode, output);
                return false;
            }
        } catch (Exception e) {
            log.error("Ollama 모델 삭제 중 오류: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 필요 시 모델을 등록하고 Ollama 모델 이름을 반환한다.
     */
    public String ensureModelRegistered(String ggufFilePath) {
        String ollamaName = generateOllamaModelName(ggufFilePath);
        if (ollamaName == null) return null;

        if (!isModelRegistered(ollamaName)) {
            log.info("Ollama에 모델 '{}' 미등록 - 자동 등록 시작", ollamaName);
            boolean success = registerModel(ggufFilePath, ollamaName);
            if (!success) {
                log.error("Ollama 자동 등록 실패: {}", ollamaName);
                return null;
            }
        } else {
            log.info("Ollama에 모델 '{}' 이미 등록됨", ollamaName);
        }

        return ollamaName;
    }
}
