package com.gaokao.agent.rag;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RagServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void keywordRagReturnsMatchingDocument() throws IOException {
        Path policies = tempDir.resolve("policies");
        Files.createDirectories(policies);
        Files.writeString(policies.resolve("a.md"),
                "平行志愿遵循分数优先、遵循志愿、一轮投档的原则。", StandardCharsets.UTF_8);
        Files.writeString(policies.resolve("b.md"),
                "专业调剂会带来冷门专业的风险，需要谨慎考虑。", StandardCharsets.UTF_8);

        KeywordRagService rag = new KeywordRagService(policies);
        String result = rag.search("平行志愿 冲稳保", 3);

        assertTrue(result.contains("平行志愿"));
        assertFalse(result.contains("调剂"));
    }

    @Test
    void vectorRagReturnsSemanticallyCloseChunk() throws IOException {
        Path policies = tempDir.resolve("policies");
        Files.createDirectories(policies);
        Files.writeString(policies.resolve("parallel.md"),
                "平行志愿录取规则：分数优先，遵循志愿，一轮投档，被投档后不再检索后续志愿。",
                StandardCharsets.UTF_8);
        Files.writeString(policies.resolve("health.md"),
                "体检结果中色盲色弱考生报考部分专业会受到限制，需要仔细阅读招生章程。",
                StandardCharsets.UTF_8);

        VectorRagService rag = new VectorRagService(new FakeEmbeddingModel(), policies);
        String result = rag.search("平行志愿投档规则", 3);

        assertTrue(result.contains("平行志愿"), "检索结果应包含平行志愿文档内容");
        assertTrue(result.contains("一轮投档"));
    }
}
