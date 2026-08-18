package com.gaokao.agent.rag;

public interface RagService {
    String search(String query, int maxResults);

    String reindex();

    String status();
}
