package com.gaokao.agent.tools;

import com.gaokao.agent.config.AppConfig;
import com.gaokao.agent.core.BackgroundService;
import com.gaokao.agent.core.MemoryStore;
import com.gaokao.agent.core.SkillLoader;
import com.gaokao.agent.core.SubagentService;
import com.gaokao.agent.core.TaskStore;
import com.gaokao.agent.core.TodoService;
import com.gaokao.agent.core.ToolRegistry;
import com.gaokao.agent.domain.AdmissionRecord;
import com.gaokao.agent.domain.AdmissionRepository;
import com.gaokao.agent.domain.RecommendationEngine;
import com.gaokao.agent.rag.RagService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 工具工厂：集中注册所有工具，等价于教学项目 s02 的 TOOL_HANDLERS。
 * 主循环只认识 ToolRegistry，因此新增工具不需要改动循环。
 */
public final class ToolFactory {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public record ToolContext(
            AppConfig config,
            AdmissionRepository repository,
            RecommendationEngine engine,
            RagService rag,
            SkillLoader skills,
            TodoService todo,
            MemoryStore memory,
            TaskStore tasks,
            BackgroundService background,
            SubagentService subagent) {
    }

    private ToolFactory() {
    }

    public static ToolRegistry buildMainRegistry(ToolContext ctx) {
        ToolRegistry registry = new ToolRegistry();

        registry.register("query_admissions",
                tool("query_admissions", "按省份和科类查询往年院校录取分数线",
                        JsonObjectSchema.builder()
                                .addStringProperty("province", "省份，例如 四川")
                                .addStringProperty("category", "科类：物理类 或 历史类")
                                .required("province", "category")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    String province = arg(args, "province");
                    String category = arg(args, "category");
                    List<AdmissionRecord> rows = ctx.repository().query(province, category);
                    if (rows.isEmpty()) {
                        return "(没有找到 " + province + " " + category + " 的录取数据)";
                    }
                    StringBuilder sb = new StringBuilder("## 录取记录: " + province + " " + category + "\n");
                    sb.append("| 年份 | 院校 | 专业 | 最低分 | 位次 |\n");
                    sb.append("| --- | --- | --- | --- | --- |\n");
                    for (AdmissionRecord row : rows) {
                        sb.append("| ").append(row.year())
                                .append(" | ").append(row.university())
                                .append(" | ").append(row.major())
                                .append(" | ").append(row.minScore())
                                .append(" | ").append(row.minRank() == null ? "-" : row.minRank())
                                .append(" |\n");
                    }
                    return sb.toString();
                });

        registry.register("recommend",
                tool("recommend", "根据成绩、省份、科类计算冲稳保三档志愿建议",
                        JsonObjectSchema.builder()
                                .addIntegerProperty("score", "高考成绩")
                                .addStringProperty("province", "省份，例如 四川")
                                .addStringProperty("category", "科类：物理类 或 历史类")
                                .required("score", "province", "category")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    int score = intArg(args, "score", -1);
                    if (score <= 0) {
                        return "Error: score 必须是正整数";
                    }
                    return ctx.engine().toMarkdown(score, arg(args, "province"), arg(args, "category"));
                });

        registry.register("search_policy_docs",
                tool("search_policy_docs", "检索高考政策文档（平行志愿、冲稳保、调剂退档、位次等），结果带来源",
                        JsonObjectSchema.builder()
                                .addStringProperty("query", "检索词")
                                .addIntegerProperty("maxResults", "最多返回条数，默认 3")
                                .required("query")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    int max = intArg(args, "maxResults", 3);
                    return ctx.rag().search(arg(args, "query"), Math.max(1, max));
                });

        registry.register("load_skill",
                tool("load_skill", "按名称加载完整技能内容",
                        JsonObjectSchema.builder()
                                .addStringProperty("name", "技能名，例如 gaokao-advisor")
                                .required("name")
                                .build()),
                json -> ctx.skills().load(arg(parse(json), "name")));

        registry.register("todo_write",
                tool("todo_write", "维护当前任务清单，todos 是 JSON 数组字符串",
                        JsonObjectSchema.builder()
                                .addStringProperty("todos", "JSON 数组字符串，如 [{\"content\":\"查数据\",\"status\":\"pending\"}]")
                                .required("todos")
                                .build()),
                json -> ctx.todo().update(arg(parse(json), "todos")));

        registry.register("remember",
                tool("remember", "把考生偏好保存到跨会话记忆",
                        JsonObjectSchema.builder()
                                .addStringProperty("key", "记忆键，例如 province")
                                .addStringProperty("value", "记忆值，例如 四川")
                                .required("key", "value")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    return ctx.memory().remember(arg(args, "key"), arg(args, "value"));
                });

        registry.register("save_plan",
                tool("save_plan", "把志愿建议报告保存到 outputs 沙箱目录（写入类操作，需要权限）",
                        JsonObjectSchema.builder()
                                .addStringProperty("fileName", "文件名，例如 plan-2026.md")
                                .addStringProperty("content", "报告全文")
                                .required("fileName", "content")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    String fileName = arg(args, "fileName");
                    String content = arg(args, "content");
                    Path target = ctx.config().outputDir().resolve(fileName).normalize();
                    if (!target.startsWith(ctx.config().outputDir().toAbsolutePath().normalize())) {
                        return "Error: 路径越出沙箱目录";
                    }
                    try {
                        Files.createDirectories(target.getParent());
                        Files.writeString(target, content, StandardCharsets.UTF_8);
                        return "已保存到 " + target;
                    } catch (IOException e) {
                        return "Error: " + e.getMessage();
                    }
                });

        registry.register("create_task",
                tool("create_task", "创建持久化任务",
                        JsonObjectSchema.builder()
                                .addStringProperty("subject", "任务主题")
                                .addStringProperty("description", "任务描述")
                                .addStringProperty("blockedBy", "依赖任务 id，逗号分隔，可省略")
                                .required("subject")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    List<String> blockedBy = splitIds(arg(args, "blockedBy"));
                    return ctx.tasks().create(arg(args, "subject"), arg(args, "description"), blockedBy);
                });

        registry.register("list_tasks",
                tool("list_tasks", "列出所有持久化任务", null),
                json -> ctx.tasks().list());

        registry.register("update_task",
                tool("update_task", "更新任务状态或负责人",
                        JsonObjectSchema.builder()
                                .addStringProperty("id", "任务 id")
                                .addStringProperty("status", "pending/in_progress/completed/blocked")
                                .addStringProperty("owner", "负责人，可省略")
                                .required("id", "status")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    return ctx.tasks().update(arg(args, "id"), arg(args, "status"), arg(args, "owner"));
                });

        registry.register("run_background_task",
                tool("run_background_task", "提交后台任务（例如 reindex 重建 RAG 索引），高风险操作需要权限",
                        JsonObjectSchema.builder()
                                .addStringProperty("name", "任务名：reindex 或其他")
                                .required("name")
                                .build()),
                json -> {
                    String name = arg(parse(json), "name");
                    Runnable work;
                    if ("reindex".equals(name)) {
                        work = ctx.rag()::reindex;
                    } else {
                        work = () -> {
                            try {
                                Thread.sleep(5000);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        };
                    }
                    return ctx.background().submit(name, work);
                });

        registry.register("background_task_status",
                tool("background_task_status", "查询后台任务状态",
                        JsonObjectSchema.builder()
                                .addStringProperty("id", "后台任务 id")
                                .required("id")
                                .build()),
                json -> ctx.background().status(arg(parse(json), "id")));

        registry.register("spawn_researcher",
                tool("spawn_researcher", "派生子 agent 研究一个子问题，只返回结论",
                        JsonObjectSchema.builder()
                                .addStringProperty("question", "子问题描述")
                                .required("question")
                                .build()),
                json -> ctx.subagent().run(arg(parse(json), "question")));

        return registry;
    }

    public static ToolRegistry buildSubagentRegistry(ToolContext ctx) {
        ToolRegistry registry = new ToolRegistry();
        registry.register("query_admissions",
                tool("query_admissions", "查询往年录取分数线",
                        JsonObjectSchema.builder()
                                .addStringProperty("province", "省份")
                                .addStringProperty("category", "物理类或历史类")
                                .required("province", "category")
                                .build()),
                json -> {
                    Map<String, Object> args = parse(json);
                    List<AdmissionRecord> rows = ctx.repository().query(arg(args, "province"), arg(args, "category"));
                    StringBuilder sb = new StringBuilder();
                    for (AdmissionRecord row : rows) {
                        sb.append(row.year()).append(" ").append(row.university()).append(" ")
                                .append(row.major()).append(" ").append(row.minScore()).append("\n");
                    }
                    return sb.isEmpty() ? "(无数据)" : sb.toString();
                });
        registry.register("search_policy_docs",
                tool("search_policy_docs", "检索政策文档",
                        JsonObjectSchema.builder()
                                .addStringProperty("query", "检索词")
                                .required("query")
                                .build()),
                json -> ctx.rag().search(arg(parse(json), "query"), 3));
        registry.register("load_skill",
                tool("load_skill", "加载技能内容",
                        JsonObjectSchema.builder()
                                .addStringProperty("name", "技能名")
                                .required("name")
                                .build()),
                json -> ctx.skills().load(arg(parse(json), "name")));
        return registry;
    }

    private static ToolSpecification tool(String name, String description, JsonObjectSchema parameters) {
        ToolSpecification.Builder builder = ToolSpecification.builder()
                .name(name)
                .description(description);
        if (parameters != null) {
            builder.parameters(parameters);
        }
        return builder.build();
    }

    private static Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String arg(Map<String, Object> args, String key) {
        Object value = args.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private static int intArg(Map<String, Object> args, String key, int fallback) {
        Object value = args.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static List<String> splitIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
