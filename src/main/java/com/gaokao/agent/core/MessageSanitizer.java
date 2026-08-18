package com.gaokao.agent.core;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 消息清洗：OpenAI 兼容 API 要求每条 role=tool 消息必须紧跟带 tool_calls 的 assistant 消息。
 * 历史错位（例如某轮中断或压缩边界）会产生孤立 tool 消息导致请求被拒，这里在每次请求前做防御性修复。
 */
public final class MessageSanitizer {

    private MessageSanitizer() {
    }

    public static List<ChatMessage> sanitize(List<ChatMessage> messages) {
        List<ChatMessage> result = new ArrayList<>();
        Set<String> pendingToolCallIds = new HashSet<>();
        for (ChatMessage message : messages) {
            if (message instanceof ToolExecutionResultMessage tool) {
                if (tool.id() != null && pendingToolCallIds.contains(tool.id())) {
                    result.add(message);
                } else {
                    result.add(UserMessage.from("[丢弃的孤立工具结果: " + tool.toolName() + "]"));
                }
                continue;
            }
            pendingToolCallIds.clear();
            if (message instanceof AiMessage ai && ai.hasToolExecutionRequests()) {
                for (ToolExecutionRequest request : ai.toolExecutionRequests()) {
                    pendingToolCallIds.add(request.id());
                }
            }
            result.add(message);
        }
        return result;
    }
}
