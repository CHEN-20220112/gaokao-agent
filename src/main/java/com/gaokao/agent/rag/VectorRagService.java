package com.gaokao.agent.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 向量 RAG：加载 policy 文档 -> 切块 -> embedding -> 内存向量库 -> 语义检索。
 * 检索结果带来源与相似度，供 agent 引用。
 */
public class VectorRagService implements RagService {

    private final EmbeddingModel embeddingModel;
    private final Path policiesDir;
    private final DocumentSplitter splitter = DocumentSplitters.recursive(300, 60);
    private final EmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();
    private int documentCount = 0;
    private int chunkCount = 0;

    public VectorRagService(EmbeddingModel embeddingModel, Path policiesDir) {
        this.embeddingModel = embeddingModel;
        this.policiesDir = policiesDir;
        reindex();
    }

    @Override
    public synchronized String search(String query, int maxResults) {
        if (chunkCount == 0) {
            return "(知识库为空，请先 reindex)";
        }
        Embedding queryEmbedding = embeddingModel.embed(query).content();
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(maxResults)
                .minScore(0.3)
                .build();
        List<EmbeddingMatch<TextSegment>> matches = store.search(request).matches();
        if (matches.isEmpty()) {
            return "(未找到相关文档)";
        }
        StringBuilder sb = new StringBuilder();
        for (EmbeddingMatch<TextSegment> match : matches) {
            sb.append(String.format("【相似度 %.2f】%s%n%n",
                    match.score(), match.embedded().text()));
        }
        return sb.toString().strip();
    }

    @Override
    public synchronized String reindex() {
        store.removeAll();
        documentCount = 0;
        chunkCount = 0;
        if (!Files.isDirectory(policiesDir)) {
            return "reindexed 0 documents";
        }
        List<TextSegment> segments = new ArrayList<>();
        try (Stream<Path> files = Files.list(policiesDir)) {
            List<Path> paths = files.filter(p -> p.toString().endsWith(".md")).sorted().toList();
            for (Path path : paths) {
                String source = path.getFileName().toString();
                String content = Files.readString(path, StandardCharsets.UTF_8);
                Document document = Document.from("【" + source + "】\n" + content);
                List<TextSegment> chunks = splitter.split(document);
                segments.addAll(chunks);
                chunkCount += chunks.size();
                documentCount++;
            }
        } catch (IOException ignored) {
            // no docs
        }
        List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
        for (int i = 0; i < segments.size(); i++) {
            store.add(embeddings.get(i), segments.get(i));
        }
        return "reindexed " + documentCount + " documents, " + chunkCount + " chunks";
    }

    @Override
    public String status() {
        return "vector-rag, " + documentCount + " documents, " + chunkCount + " chunks";
    }
}
