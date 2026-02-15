package com.docchat.demo.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path dotenvPath = findDotenvFile();
        if (dotenvPath == null) {
            return;
        }

        try {
            Map<String, Object> envVars = new HashMap<>();
            Files.readAllLines(dotenvPath).forEach(line -> {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    return;
                }
                int idx = line.indexOf('=');
                if (idx > 0) {
                    String key = line.substring(0, idx).trim();
                    String value = line.substring(idx + 1).trim();
                    envVars.put(key, value);
                }
            });

            environment.getPropertySources().addFirst(new MapPropertySource("dotenv", envVars));
        } catch (IOException e) {
            // .env 파일 읽기 실패 시 무시
        }
    }

    private Path findDotenvFile() {
        // 1. 현재 working directory
        Path path = Path.of(".env");
        if (Files.exists(path)) return path;

        // 2. 상위 디렉토리 (demo/ 에서 실행 시 프로젝트 루트)
        path = Path.of("../.env");
        if (Files.exists(path)) return path;

        return null;
    }
}
