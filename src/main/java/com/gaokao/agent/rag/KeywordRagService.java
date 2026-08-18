package com.gaokao.agent.rag;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 关键词降级检索：无 embedding API 时使用，保证 RAG 管线始终可用。
 */
public class KeywordRagService implements RagService {

    private record Doc(String source, String content) {
    }

    private final Path policiesDir;
    private final List<Doc> docs = new ArrayList<>();

    public KeywordRagService(Path policiesDir) {
        this.policiesDir = policiesDir;
        reindex();
    }

    @Override
    public synchronized String search(String query, int maxResults) {
        if (query == null || query.isBlank()) {
            return "(检索词为空)";
        }
        String[] terms = query.split("\\s+");
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Doc doc : docs) {
            String matchedTerm = firstMatchedTerm(doc.content(), terms);
            if (matchedTerm != null) {
                sb.append("【来源: ").append(doc.source()).append("】\n")
                        .append(snippet(doc.content(), matchedTerm)).append("\n\n");
                if (++count >= maxResults) {
                    break;
                }
            }
        }
        return count == 0 ? "(未找到相关文档)" : sb.toString().strip();
    }

    private String firstMatchedTerm(String content, String[] terms) {
        if (content.contains(String.join(" ", terms))) {
            return String.join(" ", terms);
        }
        for (String term : terms) {
            if (term.length() >= 2 && content.contains(term)) {
                return term;
            }
        }
        return null;
    }

    @Override
    public synchronized String reindex() {
        docs.clear();
        if (!Files.isDirectory(policiesDir)) {
            return "reindexed 0 documents";
        }
        try (Stream<Path> files = Files.list(policiesDir)) {
            files.filter(p -> p.toString().endsWith(".md"))
                    .sorted()
                    .forEach(p -> {
                        try {
                            docs.add(new Doc(p.getFileName().toString(),
                                    Files.readString(p, StandardCharsets.UTF_8)));
                        } catch (IOException ignored) {
                            // skip unreadable file
                        }
                    });
        } catch (IOException ignored) {
            // no docs
        }
        return "reindexed " + docs.size() + " documents";
    }

    @Override
    public String status() {
        return "keyword-rag, " + docs.size() + " documents";
    }

    private String snippet(String content, String query) {
        int index = content.indexOf(query);
        int start = Math.max(0, index - 100);
        int end = Math.min(content.length(), index + query.length() + 200);
        return content.substring(start, end).replace('\n', ' ');
    }
}
