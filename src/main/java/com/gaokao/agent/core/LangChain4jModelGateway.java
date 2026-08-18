package com.gaokao.agent.core;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.List;

public class LangChain4jModelGateway implements ModelGateway {

    private final ChatModel model;

    public LangChain4jModelGateway(ChatModel model) {
        this.model = model;
    }

    @Override
    public ChatResponse generate(List<ChatMessage> messages, List<ToolSpecification> tools) {
        ChatRequest request = ChatRequest.builder()
                .messages(messages)
                .toolSpecifications(tools)
                .build();
        return model.chat(request);
    }
}
