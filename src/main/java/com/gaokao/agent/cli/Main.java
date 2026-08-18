package com.gaokao.agent.cli;

import com.gaokao.agent.config.AppConfig;
import com.gaokao.agent.core.AgentLoop;
import com.gaokao.agent.core.BackgroundService;
import com.gaokao.agent.core.ContextCompactor;
import com.gaokao.agent.core.CronScheduler;
import com.gaokao.agent.core.ErrorRecovery;
import com.gaokao.agent.core.HookBus;
import com.gaokao.agent.core.LangChain4jModelGateway;
import com.gaokao.agent.core.MemoryStore;
import com.gaokao.agent.core.ModelGateway;
import com.gaokao.agent.core.PermissionApprover;
import com.gaokao.agent.core.PermissionGuard;
import com.gaokao.agent.core.SkillLoader;
import com.gaokao.agent.core.SubagentService;
import com.gaokao.agent.core.SystemPromptAssembler;
import com.gaokao.agent.core.TaskStore;
import com.gaokao.agent.core.TodoService;
import com.gaokao.agent.core.ToolRegistry;
import com.gaokao.agent.domain.AdmissionRepository;
import com.gaokao.agent.domain.RecommendationEngine;
import com.gaokao.agent.rag.EmbeddingModelFactory;
import com.gaokao.agent.rag.KeywordRagService;
import com.gaokao.agent.rag.RagService;
import com.gaokao.agent.rag.VectorRagService;
import com.gaokao.agent.tools.ToolFactory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        boolean forceStub = Arrays.asList(args).contains("--stub");
        boolean demo = Arrays.asList(args).contains("--demo");
        AppConfig config = AppConfig.fromEnv(forceStub);

        if (config.stubMode()) {
            if (demo) {
                new StubCli(config).runDemo();
                return;
            }
            new StubCli(config).run();
            return;
        }

        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);

        ChatModel chatModel = OpenAiChatModel.builder()
                .baseUrl(config.baseUrl())
                .apiKey(config.apiKey())
                .modelName(config.modelName())
                .temperature(0.3)
                .logRequests(config.logRequests())
                .logResponses(config.logRequests())
                .build();
        ModelGateway gateway = new ErrorRecovery(
                new LangChain4jModelGateway(chatModel), 3, 500);

        EmbeddingModel embeddingModel = EmbeddingModelFactory.create(config);
        RagService rag = (config.embeddingModelName() == null || config.embeddingModelName().isBlank())
                ? new KeywordRagService(config.dataDir().resolve("policies"))
                : new VectorRagService(embeddingModel, config.dataDir().resolve("policies"));

        AdmissionRepository repository =
                new AdmissionRepository(config.dataDir().resolve("admissions.csv"));
        RecommendationEngine engine = new RecommendationEngine(repository);
        SkillLoader skills = new SkillLoader(config.dataDir().resolve("skills"));
        MemoryStore memory = new MemoryStore(config.stateDir().resolve("memory.json"));
        TodoService todo = new TodoService();
        TaskStore tasks = new TaskStore(config.stateDir().resolve("tasks.json"));
        BackgroundService background = new BackgroundService();
        HookBus hooks = HookBus.withConsoleLogging();
        PermissionGuard guard = new PermissionGuard(config.outputDir(), config.autoApprove());
        PermissionApprover approver = (toolName, reason) -> {
            System.out.print("允许执行 " + toolName + "（" + reason + "）? [y/N] ");
            String line = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
            return line.equalsIgnoreCase("y");
        };

        ToolContextBuilder ctx = new ToolContextBuilder(config, repository, engine, rag, skills,
                todo, memory, tasks, background);
        ToolRegistry subTools = ToolFactory.buildSubagentRegistry(ctx.build(null));
        SubagentService subagent = new SubagentService(gateway, subTools, hooks,
                "你是数据研究员子 agent。只使用工具回答子问题，最后给出简洁结论。", 8);
        ToolRegistry mainTools = ToolFactory.buildMainRegistry(ctx.build(subagent));

        SystemPromptAssembler assembler = new SystemPromptAssembler(skills, memory);
        ContextCompactor compactor = new ContextCompactor(20, 30000);
        AgentLoop loop = new AgentLoop(gateway, mainTools, hooks, guard, approver,
                assembler, compactor, 20);

        CronScheduler cron = new CronScheduler();
        cron.start(CronScheduler.parseJobs(System.getenv("GAOKAO_CRON_JOBS")));

        System.out.println("高考志愿填报 agent（完整模式，模型: " + config.modelName() + "）");
        System.out.println("示例: 我考了 630 分，四川物理类，帮我做一份志愿建议");
        System.out.println("输入 q 退出。\n");

        while (true) {
            String cronMessage = cron.poll();
            if (cronMessage != null) {
                System.out.println("[定时任务] " + cronMessage);
            }
            System.out.print("gaokao >> ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isBlank()) {
                continue;
            }
            if (line.equalsIgnoreCase("q") || line.equalsIgnoreCase("exit")) {
                break;
            }
            System.out.println();
            try {
                String answer = loop.run(line);
                System.out.println(answer);
            } catch (RuntimeException e) {
                System.out.println("模型调用失败: " + e.getMessage());
                System.out.println("请检查 GAOKAO_BASE_URL、GAOKAO_MODEL、GAOKAO_API_KEY 是否匹配。");
            }
            System.out.println();
        }
        cron.shutdown();
    }

    private static class ToolContextBuilder {
        private final AppConfig config;
        private final AdmissionRepository repository;
        private final RecommendationEngine engine;
        private final RagService rag;
        private final SkillLoader skills;
        private final TodoService todo;
        private final MemoryStore memory;
        private final TaskStore tasks;
        private final BackgroundService background;

        private ToolContextBuilder(AppConfig config, AdmissionRepository repository,
                                   RecommendationEngine engine, RagService rag,
                                   SkillLoader skills, TodoService todo, MemoryStore memory,
                                   TaskStore tasks, BackgroundService background) {
            this.config = config;
            this.repository = repository;
            this.engine = engine;
            this.rag = rag;
            this.skills = skills;
            this.todo = todo;
            this.memory = memory;
            this.tasks = tasks;
            this.background = background;
        }

        private ToolFactory.ToolContext build(SubagentService subagent) {
            return new ToolFactory.ToolContext(config, repository, engine, rag, skills,
                    todo, memory, tasks, background, subagent);
        }
    }
}
