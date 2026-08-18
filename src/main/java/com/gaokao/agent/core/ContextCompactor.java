package com.gaokao.agent.core;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * 上下文压缩：对应教学项目 s08。消息过多或过长时，把最早一段压缩成摘要。
 */
public class ContextCompactor {

    private final int maxMessages;
    private final int maxChars;

    public ContextCompactor(int maxMessages, int maxChars) {
        this.maxMessages = maxMessages;
        this.maxChars = maxChars;
    }

    public void compactIfNeeded(List<ChatMessage> messages) {
        int totalChars = messages.stream().mapToInt(m -> textOf(m).length()).sum();
        if (messages.size() <= maxMessages && totalChars <= maxChars) {
            return;
        }
        if (messages.size() <= 4) {
            return;
        }
        int keep = Math.max(4, messages.size() * 3 / 5);
        List<ChatMessage> old = new ArrayList<>(messages.subList(0, messages.size() - keep));
        String summary = old.stream()
                .map(this::textOf)
                .filter(s -> !s.isBlank())
                .map(s -> s.length() > 200 ? s.substring(0, 200) + "..." : s)
                .reduce((a, b) -> a + "\n" + b)
                .orElse("");
        messages.subList(0, messages.size() - keep).clear();
        if (!summary.isBlank()) {
            messages.add(0, SystemMessage.from("早期对话摘要（已压缩）:\n" + summary));
        }
    }

    private String textOf(ChatMessage message) {
        if (message instanceof UserMessage user) {
            return user.singleText();
        }
        if (message instanceof AiMessage ai && ai.text() != null) {
            return ai.text();
        }
        if (message instanceof ToolExecutionResultMessage tool) {
            return tool.text();
        }
        if (message instanceof SystemMessage system) {
            return system.text();
        }
        return "";
    }
}
