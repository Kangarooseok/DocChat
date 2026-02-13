package com.docchat.demo.controller;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/admin/file-browser")
@Slf4j
public class FileBrowserController {

    // 모델 파일 확장자 필터 (GGUF, bin, safetensors 등 일반적인 LLM 모델 형식)
    private static final Set<String> MODEL_EXTENSIONS = Set.of(
            ".gguf", ".bin", ".safetensors", ".pt", ".pth",
            ".onnx", ".ggml", ".model", ".llamafile"
    );

    @Getter
    @Builder
    @AllArgsConstructor
    public static class FileItem {
        private String name;
        private String path;
        private boolean directory;
        private long size;
        private String sizeFormatted;
        private boolean modelFile;   // 모델 파일 여부
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class BrowseResponse {
        private String currentPath;
        private String parentPath;
        private List<FileItem> items;
    }

    /**
     * 디렉토리 내용 탐색 API
     * @param path 탐색할 디렉토리 경로 (없으면 홈 디렉토리)
     */
    @GetMapping
    public ResponseEntity<BrowseResponse> browse(@RequestParam(required = false) String path) {
        try {
            // 기본 경로: 사용자 홈 디렉토리
            String targetPath = (path == null || path.isEmpty())
                    ? System.getProperty("user.home")
                    : path;

            Path dirPath = Paths.get(targetPath).toRealPath();
            File dir = dirPath.toFile();

            if (!dir.exists() || !dir.isDirectory()) {
                return ResponseEntity.badRequest().build();
            }

            // 상위 디렉토리
            String parentPath = dir.getParent();

            // 디렉토리 내용 가져오기
            File[] files = dir.listFiles();
            List<FileItem> items = new ArrayList<>();

            if (files != null) {
                for (File file : files) {
                    // 숨김 파일 건너뛰기 (., .. 등)
                    if (file.isHidden() && file.getName().startsWith(".")) {
                        continue;
                    }

                    boolean isDir = file.isDirectory();
                    long size = isDir ? 0 : file.length();
                    String ext = getFileExtension(file.getName()).toLowerCase();
                    boolean isModelFile = !isDir && MODEL_EXTENSIONS.contains(ext);

                    // 디렉토리이거나 모델 파일만 표시
                    if (isDir || isModelFile) {
                        items.add(FileItem.builder()
                                .name(file.getName())
                                .path(file.getAbsolutePath())
                                .directory(isDir)
                                .size(size)
                                .sizeFormatted(isDir ? "-" : formatFileSize(size))
                                .modelFile(isModelFile)
                                .build());
                    }
                }
            }

            // 정렬: 디렉토리 먼저, 그 다음 파일, 이름순
            items.sort((a, b) -> {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            });

            BrowseResponse response = BrowseResponse.builder()
                    .currentPath(dirPath.toString())
                    .parentPath(parentPath)
                    .items(items)
                    .build();

            return ResponseEntity.ok(response);

        } catch (IOException e) {
            log.error("파일 탐색 실패: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * 모든 파일을 보여주는 탐색 API (모델 파일 외 다른 파일도 포함)
     */
    @GetMapping("/all")
    public ResponseEntity<BrowseResponse> browseAll(@RequestParam(required = false) String path) {
        try {
            String targetPath = (path == null || path.isEmpty())
                    ? System.getProperty("user.home")
                    : path;

            Path dirPath = Paths.get(targetPath).toRealPath();
            File dir = dirPath.toFile();

            if (!dir.exists() || !dir.isDirectory()) {
                return ResponseEntity.badRequest().build();
            }

            String parentPath = dir.getParent();
            File[] files = dir.listFiles();
            List<FileItem> items = new ArrayList<>();

            if (files != null) {
                for (File file : files) {
                    if (file.isHidden() && file.getName().startsWith(".")) {
                        continue;
                    }

                    boolean isDir = file.isDirectory();
                    long size = isDir ? 0 : file.length();
                    String ext = getFileExtension(file.getName()).toLowerCase();
                    boolean isModelFile = !isDir && MODEL_EXTENSIONS.contains(ext);

                    items.add(FileItem.builder()
                            .name(file.getName())
                            .path(file.getAbsolutePath())
                            .directory(isDir)
                            .size(size)
                            .sizeFormatted(isDir ? "-" : formatFileSize(size))
                            .modelFile(isModelFile)
                            .build());
                }
            }

            items.sort((a, b) -> {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            });

            return ResponseEntity.ok(BrowseResponse.builder()
                    .currentPath(dirPath.toString())
                    .parentPath(parentPath)
                    .items(items)
                    .build());

        } catch (IOException e) {
            log.error("파일 탐색 실패: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Ollama 실행 상태 확인 API
     */
    @GetMapping("/ollama-status")
    public ResponseEntity<Map<String, Object>> checkOllamaStatus() {
        Map<String, Object> result = new HashMap<>();
        try {
            var url = new java.net.URL("http://localhost:11434/");
            var conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(2000);
            conn.setReadTimeout(2000);
            conn.setRequestMethod("GET");
            int code = conn.getResponseCode();
            conn.disconnect();
            result.put("running", code == 200);
            result.put("message", "Ollama가 실행 중입니다");
        } catch (Exception e) {
            result.put("running", false);
            result.put("message", "Ollama가 실행되고 있지 않습니다");
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Ollama 서버 실행 API (brew services 사용)
     */
    @PostMapping("/ollama-start")
    public ResponseEntity<Map<String, Object>> startOllama() {
        Map<String, Object> result = new HashMap<>();
        try {
            // brew services start 시도
            ProcessBuilder pb = new ProcessBuilder("/usr/local/bin/brew", "services", "start", "ollama");
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line);
                }
            }
            process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);

            log.info("Ollama 시작 결과: {}", output);
            result.put("success", true);
            result.put("message", "Ollama 서버를 시작합니다");
        } catch (Exception e) {
            log.error("Ollama 시작 실패: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "Ollama를 시작할 수 없습니다. 설치 여부를 확인해주세요");
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Ollama 서버 종료 API (brew services 사용)
     */
    @PostMapping("/ollama-stop")
    public ResponseEntity<Map<String, Object>> stopOllama() {
        Map<String, Object> result = new HashMap<>();
        try {
            // brew services stop 사용 - 자동 재시작까지 해제됨
            ProcessBuilder pb = new ProcessBuilder("/usr/local/bin/brew", "services", "stop", "ollama");
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line);
                }
            }
            process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);

            log.info("Ollama 종료 결과: {}", output);
            result.put("success", true);
            result.put("message", "Ollama 서버를 종료합니다");
        } catch (Exception e) {
            log.error("Ollama 종료 실패: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "Ollama를 종료할 수 없습니다");
        }
        return ResponseEntity.ok(result);
    }

    private String getFileExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot < 0) return "";
        return fileName.substring(lastDot);
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024));
        return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }
}
