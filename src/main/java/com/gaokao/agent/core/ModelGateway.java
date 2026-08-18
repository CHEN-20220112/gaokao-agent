package com.gaokao.agent.core;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.List;

/**
 * Harness 与具体 LLM 之间的薄接口，等价于教学项目里的 client.messages.create。
 * 测试时可以用脚本化 FakeGateway 替代，不需要真实 API Key。
 */
public interface ModelGateway {
    ChatResponse generate(List<ChatMessage> messages, List<ToolSpecification> tools);
}
