package com.gaokao.agent.core;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MessageSanitizerTest {

    @Test
    void validToolSequenceIsKept() {
        List<ChatMessage> messages = List.of(
                AiMessage.from(ToolExecutionRequest.builder()
                        .id("call_1").name("load_skill").arguments("{}").build()),
                ToolExecutionResultMessage.from("call_1", "load_skill", "内容"));

        List<ChatMessage> sanitized = MessageSanitizer.sanitize(messages);

        assertEquals(2, sanitized.size());
        assertEquals(1, sanitized.stream()
                .filter(m -> m instanceof ToolExecutionResultMessage).count());
    }

    @Test
    void orphanToolResultIsReplaced() {
        List<ChatMessage> messages = List.of(
                UserMessage.from("你好"),
                ToolExecutionResultMessage.from("call_9", "remember", "结果"));

        List<ChatMessage> sanitized = MessageSanitizer.sanitize(messages);

        assertFalse(sanitized.stream()
                .anyMatch(m -> m instanceof ToolExecutionResultMessage));
        assertEquals(2, sanitized.size());
    }
}
