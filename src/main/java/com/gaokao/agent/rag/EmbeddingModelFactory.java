package com.gaokao.agent.rag;

import com.gaokao.agent.config.AppConfig;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;

public final class EmbeddingModelFactory {

    private EmbeddingModelFactory() {
    }

    public static EmbeddingModel create(AppConfig config) {
        if (config.embeddingModelName() != null && !config.embeddingModelName().isBlank()) {
            return OpenAiEmbeddingModel.builder()
                    .baseUrl(config.embeddingBaseUrl())
                    .apiKey(config.apiKey())
                    .modelName(config.embeddingModelName())
                    .build();
        }
        return new FakeEmbeddingModel();
    }
}
