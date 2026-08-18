package com.gaokao.agent.core;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.List;

/**
 * 错误恢复：对应教学项目 s11。模型调用失败时带退避重试，避免一次抖动中断整轮对话。
 */
public class ErrorRecovery implements ModelGateway {

    private final ModelGateway delegate;
    private final int maxRetries;
    private final long baseDelayMs;

    public ErrorRecovery(ModelGateway delegate, int maxRetries, long baseDelayMs) {
        this.delegate = delegate;
        this.maxRetries = maxRetries;
        this.baseDelayMs = baseDelayMs;
    }

    @Override
    public ChatResponse generate(List<ChatMessage> messages, List<ToolSpecification> tools) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                return delegate.generate(messages, tools);
            } catch (RuntimeException e) {
                last = e;
                if (attempt < maxRetries) {
                    try {
                        Thread.sleep(baseDelayMs * attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw e;
                    }
                }
            }
        }
        throw last;
    }
}
