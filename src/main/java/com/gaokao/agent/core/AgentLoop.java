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
import java.util.Map;

/**
 * Agent 主循环：对应教学项目 s01。模型决定何时调用工具、何时停止；
 * 权限、hooks、压缩等机制都挂在这个循环上，循环本身不需要改动。
 */
public class AgentLoop {

    private final ModelGateway gateway;
    private final ToolRegistry tools;
    private final HookBus hooks;
    private final PermissionGuard permissionGuard;
    private final PermissionApprover approver;
    private final SystemPromptAssembler assembler;
    private final ContextCompactor compactor;
    private final int maxTurns;
    private final List<ChatMessage> session = new ArrayList<>();

    public AgentLoop(ModelGateway gateway,
                     ToolRegistry tools,
                     HookBus hooks,
                     PermissionGuard permissionGuard,
                     PermissionApprover approver,
                     SystemPromptAssembler assembler,
                     ContextCompactor compactor,
                     int maxTurns) {
        this.gateway = gateway;
        this.tools = tools;
        this.hooks = hooks;
        this.permissionGuard = permissionGuard;
        this.approver = approver;
        this.assembler = assembler;
        this.compactor = compactor;
        this.maxTurns = maxTurns;
    }

    public String run(String userInput) {
        if (session.isEmpty()) {
            session.add(SystemMessage.from(assembler.build()));
        }

        hooks.trigger(HookBus.Event.USER_PROMPT_SUBMIT, userInput);
        session.add(UserMessage.from(userInput));

        for (int turn = 1; turn <= maxTurns; turn++) {
            compactor.compactIfNeeded(session);
            List<ChatMessage> sanitized = MessageSanitizer.sanitize(session);
            session.clear();
            session.addAll(sanitized);
            ChatResponse response = gateway.generate(session, tools.specifications());
            AiMessage aiMessage = response.aiMessage();
            session.add(aiMessage);

            if (!aiMessage.hasToolExecutionRequests()) {
                hooks.trigger(HookBus.Event.STOP, session);
                return aiMessage.text() == null ? "(模型未返回文本)" : aiMessage.text();
            }

            List<ToolExecutionResultMessage> results = new ArrayList<>();
            for (ToolExecutionRequest request : aiMessage.toolExecutionRequests()) {
                hooks.trigger(HookBus.Event.PRE_TOOL_USE, request.name());
                Map<String, Object> args = tools.parseArguments(request.arguments());
                PermissionGuard.CheckResult decision = permissionGuard.check(request.name(), args);
                String output;
                if (decision.decision() == PermissionGuard.Decision.DENY) {
                    output = "Permission denied: " + decision.reason();
                } else if (decision.decision() == PermissionGuard.Decision.ASK) {
                    boolean approved = approver.approve(request.name(), decision.reason());
                    output = approved ? safeExecute(request) : "Permission denied by user";
                } else {
                    output = safeExecute(request);
                }
                hooks.trigger(HookBus.Event.POST_TOOL_USE, request.name(), output);
                results.add(ToolExecutionResultMessage.from(request, output));
            }
            session.addAll(results);
        }
        return "Agent 达到最大轮数 (" + maxTurns + ")";
    }

    private String safeExecute(ToolExecutionRequest request) {
        try {
            return tools.execute(request.name(), request.arguments());
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }
}
