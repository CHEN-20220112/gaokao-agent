package com.gaokao.agent.config;

import java.nio.file.Path;

public record AppConfig(
        String apiKey,
        String baseUrl,
        String modelName,
        String embeddingBaseUrl,
        String embeddingModelName,
        boolean stubMode,
        boolean autoApprove,
        boolean logRequests,
        Path workDir,
        Path dataDir,
        Path stateDir,
        Path outputDir) {

    public static AppConfig fromEnv(boolean forceStub) {
        Path work = Path.of(System.getProperty("user.dir"));
        Path data = work.resolve("data");
        String baseUrl = env("GAOKAO_BASE_URL", "https://api.openai.com/v1");
        String apiKey = env("GAOKAO_API_KEY", "");
        boolean stub = forceStub || apiKey.isBlank();
        return new AppConfig(
                apiKey,
                baseUrl,
                env("GAOKAO_MODEL", ""),
                env("GAOKAO_EMBEDDING_BASE_URL", baseUrl),
                env("GAOKAO_EMBEDDING_MODEL", ""),
                stub,
                Boolean.parseBoolean(env("GAOKAO_AUTO_APPROVE", "false")),
                Boolean.parseBoolean(env("GAOKAO_LOG_REQUESTS", "false")),
                work,
                data,
                data.resolve("state"),
                work.resolve("outputs"));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
