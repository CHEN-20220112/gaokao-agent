package com.gaokao.agent.core;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentLoopTest {

    @TempDir
    Path tempDir;

    @Test
    void loopExecutesToolThenReturnsFinalAnswer() {
        ToolRegistry registry = new ToolRegistry();
        registry.register("echo",
                ToolSpecification.builder().name("echo").description("echo tool").build(),
                json -> "echo-ok");

        FakeGateway gateway = new FakeGateway();
        HookBus hooks = new HookBus();
        AtomicInteger preToolHooks = new AtomicInteger();
        hooks.register(HookBus.Event.PRE_TOOL_USE, (event, args) -> preToolHooks.incrementAndGet());

        SkillLoader skills = new SkillLoader(tempDir.resolve("skills"));
        MemoryStore memory = new MemoryStore(tempDir.resolve("memory.json"));
        SystemPromptAssembler assembler = new SystemPromptAssembler(skills, memory);
        PermissionGuard guard = new PermissionGuard(tempDir, true);

        AgentLoop loop = new AgentLoop(gateway, registry, hooks, guard,
                (tool, reason) -> true, assembler, new ContextCompactor(50, 100_000), 10);

        String answer = loop.run("hello");

        assertEquals("final answer", answer);
        assertEquals(2, gateway.calls);
        assertEquals(1, preToolHooks.get());
        assertTrue(gateway.lastMessages().stream()
                .anyMatch(m -> m instanceof ToolExecutionResultMessage t
                        && t.text().contains("echo-ok")));
    }

    @Test
    void sessionKeepsHistoryAcrossUserTurns() {
        ToolRegistry registry = new ToolRegistry();
        CountingGateway gateway = new CountingGateway();
        HookBus hooks = new HookBus();
        SkillLoader skills = new SkillLoader(tempDir.resolve("skills"));
        MemoryStore memory = new MemoryStore(tempDir.resolve("memory.json"));
        SystemPromptAssembler assembler = new SystemPromptAssembler(skills, memory);
        PermissionGuard guard = new PermissionGuard(tempDir, true);

        AgentLoop loop = new AgentLoop(gateway, registry, hooks, guard,
                (tool, reason) -> true, assembler, new ContextCompactor(50, 100_000), 10);

        assertEquals("answer 1", loop.run("我考了520分"));
        assertEquals("answer 2", loop.run("我是河南物理类考生"));

        assertTrue(gateway.messagesAtCall(1).stream()
                .anyMatch(m -> m instanceof UserMessage u
                        && u.singleText().contains("520")));
        assertTrue(gateway.messagesAtCall(1).stream()
                .anyMatch(m -> m instanceof UserMessage u
                        && u.singleText().contains("河南")));
    }

    private static class FakeGateway implements ModelGateway {
        private int calls = 0;
        private List<ChatMessage> lastMessages = List.of();
        private boolean firstCall = true;

        @Override
        public ChatResponse generate(List<ChatMessage> messages, List<ToolSpecification> tools) {
            calls++;
            lastMessages = List.copyOf(messages);
            if (firstCall) {
                firstCall = false;
                ToolExecutionRequest request = ToolExecutionRequest.builder()
                        .id("call_1")
                        .name("echo")
                        .arguments("{}")
                        .build();
                return ChatResponse.builder().aiMessage(AiMessage.from(request)).build();
            }
            return ChatResponse.builder().aiMessage(AiMessage.from("final answer")).build();
        }

        private List<ChatMessage> lastMessages() {
            return lastMessages;
        }
    }

    private static class CountingGateway implements ModelGateway {
        private int calls = 0;
        private final List<List<ChatMessage>> captured = new java.util.ArrayList<>();

        @Override
        public ChatResponse generate(List<ChatMessage> messages, List<ToolSpecification> tools) {
            calls++;
            captured.add(List.copyOf(messages));
            return ChatResponse.builder()
                    .aiMessage(AiMessage.from("answer " + calls))
                    .build();
        }

        private List<ChatMessage> messagesAtCall(int zeroBasedCall) {
            return captured.get(zeroBasedCall);
        }
    }
}
