# Gaokao Application Agent

高考志愿填报 agent：把 learn-claude-code 课程里的 20 个 harness 机制移植到 Java + LangChain4j，并用 RAG 提供政策知识检索。用户输入成绩、省份和科类后，agent 会查询往年录取数据、检索政策文档，并输出冲稳保三档志愿建议。

## 技术栈

- Java 17+ / Maven
- LangChain4j 1.18（ChatModel、ToolSpecification、EmbeddingModel、EmbeddingStore）
- RAG：`data/policies/` 文档切块 + embedding + 内存向量检索，无 Embedding API 时自动降级为关键词检索
- 规则引擎：`RecommendationEngine` 计算冲稳保，不依赖 LLM，可离线演示

## 快速开始

### 1. 无需 API Key 的演示（stub 模式）

```bash
mvn compile
mvn exec:java "-Dexec.args=--stub --demo"
```

`--demo` 会直接运行两个示例成绩的完整推荐报告；不带 `--demo` 则进入交互模式：

```bash
mvn exec:java "-Dexec.args=--stub"
# 输入: 成绩 630 物理类 四川
```

### 2. 完整 agent 模式

复制 `.env.example` 为 `.env`（或设置同名环境变量），至少配置：

```bash
GAOKAO_API_KEY=你的key
GAOKAO_BASE_URL=https://open.bigmodel.cn/api/paas/v4   # 或任意 OpenAI 兼容地址
GAOKAO_MODEL=glm-4.6
```

然后运行：

```bash
mvn exec:java
```

在完整模式下，agent 会使用工具查询数据、检索政策、维护任务清单、保存报告（写文件需要权限确认），并可用 `spawn_researcher` 派生子 agent。

## 数据格式

录取数据在 `data/admissions.csv`，当前为示例数据，字段如下：

```csv
year,province,category,batch,university,major,min_score,min_rank,note
2025,四川,物理类,本科一批,清华大学,计算机类,708,,示例数据
```

把真实数据按同样格式替换即可，建议补充分数段覆盖和位次字段。政策文档放在 `data/policies/*.md`，RAG 启动时自动索引。

## 项目结构

```text
gaokao-agent/
  src/main/java/com/gaokao/agent/
    cli/        CLI 入口：Main、StubCli（离线演示）
    config/     AppConfig：环境变量配置
    core/       AgentLoop、ToolRegistry、HookBus、PermissionGuard、
                TodoService、SkillLoader、MemoryStore、ContextCompactor、
                ErrorRecovery、TaskStore、BackgroundService、CronScheduler、SubagentService
    domain/     AdmissionRecord、AdmissionRepository、RecommendationEngine
    rag/        VectorRagService、KeywordRagService、FakeEmbeddingModel
    tools/      ToolFactory：所有工具注册
  data/
    admissions.csv     录取分数线（示例）
    policies/          政策文档（RAG 知识源）
    skills/            技能目录（s07 两级加载）
  src/test/java/       单元测试（FakeGateway，不调真实模型）
```

## 测试

```bash
mvn test
```

测试覆盖推荐引擎、权限沙箱、agent 循环（脚本化模型）、RAG 检索和记忆持久化。

## 与学习项目的对应关系

20 个章节机制在本项目的落点见 `docs/HARNESS_MAP.md`。
