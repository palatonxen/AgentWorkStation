# Mini-Lynxe Workstation v2 学习指南

本指南给出推荐阅读和实践顺序。建议一边读代码一边运行页面或 API，不要先追求扩展功能。

## 推荐阅读顺序

1. [README.md](README.md)：先跑起来，理解项目定位和示例流程。
2. [DESIGN.md](DESIGN.md)：理解整体架构和模块边界。
3. [API_EXAMPLES.md](API_EXAMPLES.md)：用 API 手动创建模板、发布工具、执行和查询详情。
4. `src/main/java/com/example/minilynxe/template`：理解模板。
5. `src/main/java/com/example/minilynxe/publish`：理解发布工具。
6. `src/main/java/com/example/minilynxe/runtime`：理解执行上下文。
7. `src/main/java/com/example/minilynxe/orchestration` 和 `agent`：理解步骤编排和 Agent 循环。
8. `src/main/java/com/example/minilynxe/recorder`：理解执行记录。
9. `src/test/java/com/example/minilynxe`：看测试如何证明核心行为。

## 第一阶段：理解模板

先看：

- `FuncAgentTemplate`
- `FuncAgentStep`
- `FuncAgentTemplateService`
- `FuncAgentTemplateController`

要理解的问题：

- 一个 Func-Agent 模板由哪些字段构成？
- 为什么模板要拆成多个 Step？
- `stepOrder` 为什么要唯一？
- 每个 Step 的 `allowedToolKeys` 起什么作用？

建议操作：

1. 打开 `/templates`。
2. 创建一个两步模板。
3. 查看模板详情中的步骤顺序和工具白名单。
4. 看 `FuncAgentTemplateServiceTests` 中的服务层测试。

学习重点：模板只是定义，不负责执行。

## 第二阶段：理解发布工具

再看：

- `PublishedFuncAgent`
- `PublishedFuncAgentService`
- `PublishController`

要理解的问题：

- 模板和发布工具有什么区别？
- 为什么执行入口不直接传 `templateId`？
- `serviceGroup + toolName` 为什么要唯一？
- 禁用发布工具后为什么不能执行？

建议操作：

1. 创建模板。
2. 发布为 `demo.apiSummary`。
3. 打开 `/published-agents` 查看发布结果。
4. 禁用该工具，再尝试执行。

学习重点：发布层把“模板定义”变成“可调用能力”。

## 第三阶段：理解执行上下文

再看：

- `MiniExecutionContext`
- `ExecutionContextFactory`
- `RequestSource`

要理解的问题：

- `runId`、`rootRunId`、`currentRunId` 有什么区别？
- `inputParams` 如何保留？
- `previousStepResults` 如何在步骤间传递？
- `finished` 和 `finalResult` 什么时候设置？

建议操作：

1. 执行一个同步任务。
2. 打开详情页面。
3. 对照 `ExecutionContextFactoryTests` 看上下文字段如何初始化。

学习重点：上下文是连接 Run、Step、Agent 和 Tool 的运行时载体。

## 第四阶段：理解 MiniDynamicAgent

再看：

- `MiniDynamicAgent`
- `MiniAgentLoop`
- `MiniAgentMessageBuilder`
- `LlmClientPort`
- `ToolCallDispatcher`

要理解的问题：

- Agent 为什么不是一次普通模型调用？
- 每轮 Think-Act-Tool 如何记录？
- 工具调用失败时如何停止？
- `terminateTool` 如何提前结束工作流？
- 超过 `maxStepsPerAgent` 会怎样？

建议操作：

1. 看 `MiniDynamicAgentTests`。
2. 重点看普通文本完成、工具调用完成、未授权工具、terminate、超过最大轮次几个用例。
3. 手动把某个 Step 的工具白名单改窄，再观察执行失败记录。

学习重点：这是学习版有限轮 Agent 循环，不是完整生产级 Agent 框架。

## 第五阶段：理解执行记录

再看：

- `ExecutionRecorder`
- `RunDetailQueryService`
- `AgentRun`
- `StepRunRecord`
- `ThinkActRecord`
- `ToolCallRecord`

要理解的问题：

- 为什么要记录 Run、Step、ThinkAct、ToolCall 四层？
- 失败信息保存在哪一层？
- 页面详情树如何从数据库查询出来？
- 同步和异步执行为什么都能查详情？

建议操作：

1. 执行一个示例工具。
2. 打开 `/runs/{runId}`。
3. 对照数据库表或详情 API 查看记录树。
4. 看 `ExecutionRecorderTests`。

学习重点：执行记录让 Agent 工作站比普通 ChatBot 更可调试。

## 第六阶段：对照 Lynxe 原项目

完成前五阶段后，再对照 Lynxe 类项目中的概念。

可以按以下关系理解：

| 学习项目 | Lynxe 类概念 |
| --- | --- |
| `FuncAgentTemplate` | Func-Agent 配置 / 模板 |
| `PublishedFuncAgent` | 发布后的服务或工具 |
| `MiniExecutionContext` | ExecutionContext |
| `AgentOrchestrator` | 编排器 |
| `MiniDynamicAgent` | Agent 执行单元 |
| `ToolRegistry` | 工具注册与白名单 |
| `ExecutionRecorder` | 执行轨迹 / 调试记录 |

需要注意的简化点：

- 本项目只做顺序步骤，不做复杂 DAG。
- 本项目的 MCP 是 `MockMcpTools`，不是真实 MCP 网关。
- 本项目的真实模型工具调用是简化 JSON 协议，不是完整 Tool Calling 平台。
- 本项目异步执行基于 Spring `@Async`，不做分布式任务调度。
- 本项目没有多租户、权限、审计、配额、任务恢复等生产能力。

## 建议练习

1. 新建一个“会议纪要助手”模板，并发布为 `meeting.minutes`。
2. 给某一步只允许 `builtin.observationTool`，观察未授权工具调用如何失败。
3. 调用异步执行接口，轮询详情直到 `COMPLETED`。
4. 在 H2 Console 中查看 `agent_run`、`step_run_record`、`think_act_record`、`tool_call_record`。
5. 阅读测试，确认每个核心行为都有对应断言。
