package com.gaokao.agent.core;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.ArrayList;
import java.util.List;

/**
 * 子 agent：对应教学项目 s06。独立上下文、受限工具集，只把结论带回主循环。
 */
public class SubagentService {

    private final ModelGateway gateway;
    private final ToolRegistry tools;
    private final HookBus hooks;
    private final String role;
    private final int maxTurns;

    public SubagentService(ModelGateway gateway, ToolRegistry tools, HookBus hooks,
                           String role, int maxTurns) {
        this.gateway = gateway;
        this.tools = tools;
        this.hooks = hooks;
        this.role = role;
        this.maxTurns = maxTurns;
    }

    public String run(String task) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(SystemMessage.from(role));
        messages.add(UserMessage.from(task));

        for (int turn = 1; turn <= maxTurns; turn++) {
            ChatResponse response = gateway.generate(messages, tools.specifications());
            AiMessage aiMessage = response.aiMessage();
            messages.add(aiMessage);
            if (!aiMessage.hasToolExecutionRequests()) {
                hooks.trigger(HookBus.Event.STOP, "subagent");
                return aiMessage.text() == null ? "(子 agent 未返回文本)" : aiMessage.text();
            }
            List<ToolExecutionResultMessage> results = new ArrayList<>();
            for (ToolExecutionRequest request : aiMessage.toolExecutionRequests()) {
                hooks.trigger(HookBus.Event.PRE_TOOL_USE, "subagent:" + request.name());
                String output;
                try {
                    output = tools.execute(request.name(), request.arguments());
                } catch (Exception e) {
                    output = "Error: " + e.getMessage();
                }
                hooks.trigger(HookBus.Event.POST_TOOL_USE, "subagent:" + request.name(), output);
                results.add(ToolExecutionResultMessage.from(request, output));
            }
            messages.addAll(results);
        }
        return "(子 agent 达到最大轮数)";
    }
}
