# Harness 机制映射表

本表把 learn-claude-code 的 20 个教学机制对应到本项目实现。状态说明：✅ 已实现，🔜 规划中。

| 章节 | 机制 | 本项目实现 | 状态 |
| --- | --- | --- | --- |
| s01 | Agent Loop | `core/AgentLoop.java`：模型决定工具调用与停止，循环不变 | ✅ |
| s02 | Tool Use | `core/ToolRegistry.java` + `tools/ToolFactory.java`：schema + handler 分发，加工具不改循环 | ✅ |
| s03 | Permission | `core/PermissionGuard.java`：拒绝名单、沙箱路径校验、写文件需人工批准 | ✅ |
| s04 | Hooks | `core/HookBus.java`：USER_PROMPT_SUBMIT / PRE_TOOL_USE / POST_TOOL_USE / STOP | ✅ |
| s05 | TodoWrite | `core/TodoService.java` + `todo_write` 工具 | ✅ |
| s06 | Subagent | `core/SubagentService.java` + `spawn_researcher` 工具，独立上下文、受限工具集 | ✅ |
| s07 | Skill Loading | `core/SkillLoader.java`：目录进 SYSTEM，`load_skill` 按需加载完整内容 | ✅ |
| s08 | Context Compact | `core/ContextCompactor.java`：超阈值时把早期消息压缩为摘要 | ✅ |
| s09 | Memory | `core/MemoryStore.java`：文件持久化跨会话记忆 + `remember` 工具 | ✅ |
| s10 | System Prompt | `core/SystemPromptAssembler.java`：角色、记忆、技能目录分块组装 | ✅ |
| s11 | Error Recovery | `core/ErrorRecovery.java`：退避重试；工具异常返回给模型继续处理 | ✅ |
| s12 | Task System | `core/TaskStore.java`：JSON 持久化任务、状态流转、依赖字段 | ✅ |
| s13 | Background Tasks | `core/BackgroundService.java` + `run_background_task` 工具 | ✅ |
| s14 | Cron Scheduler | `core/CronScheduler.java`：`every Nm` / `daily HH:mm`，到点入队提醒 | ✅ |
| s15 | Agent Teams | 多个 AgentLoop 实例 + 消息总线 | 🔜 阶段二 |
| s16 | Team Protocols | 固定请求-回复协议（Request/Response 消息） | 🔜 阶段二 |
| s17 | Autonomous Agents | 空闲轮询任务板、自动认领 | 🔜 阶段二 |
| s18 | Worktree Isolation | 本项目以 outputs 沙箱目录代替 git worktree，隔离写操作 | ✅（替代方案） |
| s19 | MCP Plugin | LangChain4j MCP 模块接入外部工具 | 🔜 阶段二 |
| s20 | Comprehensive | 上述机制统一挂在同一个 `AgentLoop` 上 | ✅ |

## 阶段二规划

1. 团队：把 Planner、Researcher、RiskReviewer 各自做成独立 `AgentLoop`，通过任务文件和消息队列协作。
2. 自治：空闲轮询 `TaskStore` 中的 pending 任务并自动认领。
3. MCP：接入 LangChain4j MCP 模块，把外部搜索或数据库能力注册为工具。
4. Web UI：复用仓库 `web/` 的思路，做一个简单的 Next.js 前端。

## 设计要点

- 模型与 harness 解耦：`ModelGateway` 是唯一与 LLM 交互的接口，测试用 FakeGateway 替代，不需要 API Key。
- 工具是纯注册制：新增能力只在 `ToolFactory` 注册，主循环零改动。
- 安全边界：所有写文件操作必须落在 `outputs/` 内，路径越界直接拒绝。
- RAG 可降级：有 Embedding API 用向量检索，没有则自动使用关键词检索，演示与测试都稳定。
