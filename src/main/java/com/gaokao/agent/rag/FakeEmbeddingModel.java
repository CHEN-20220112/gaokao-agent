package com.gaokao.agent.rag;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;

import java.util.List;

/**
 * 确定性本地 embedding：用于 stub 模式与单元测试，不需要外部 API。
 * 按字符直方图生成向量，让共享关键词的文本具有更高的相似度。
 */
public class FakeEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSION = 64;

    @Override
    public Response<List<Embedding>> embedAll(List<TextSegment> textSegments) {
        List<Embedding> embeddings = textSegments.stream()
                .map(segment -> embedText(segment.text()))
                .toList();
        return Response.from(embeddings);
    }

    private Embedding embedText(String text) {
        float[] vector = new float[DIMENSION];
        for (char c : text.toCharArray()) {
            vector[Math.floorMod(c, DIMENSION)] += 1f;
        }
        float norm = 0f;
        for (float value : vector) {
            norm += value * value;
        }
        norm = (float) Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] /= norm;
            }
        }
        return new Embedding(vector);
    }
}
