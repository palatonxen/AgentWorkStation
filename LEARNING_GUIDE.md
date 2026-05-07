# AgentWorkStation 学习指南

本指南给出阶段 15 之后的推荐阅读和实践顺序。当前项目已经删除旧手写 Agent 内核，学习重点应放在真实 Graph Runtime、原生 ToolCallback 和可观察执行记录上。

## 推荐学习顺序

1. Template / Publish：先理解模板如何定义能力，以及发布工具如何用 `serviceGroup + toolName` 暴露能力。
2. ToolCallback：理解内置工具如何通过 Spring AI 原生 `ToolCallback` 暴露给模型。
3. Graph State：理解 `InvocationSnapshot` 如何变成 Graph 初始状态，step 如何写回 `stepResults`、`finished` 和 `finalResult`。
4. StepAgent：理解每个 step 如何构造 system message、user message、模型名、工具白名单和模型轮次。
5. GraphRunExecutor：理解同步、异步和子 Agent 为什么共用同一个 Graph Runtime。
6. FuncAgentToolCallback：理解已发布 Func-Agent 如何被另一个 Agent 当作工具调用，并形成 child run。
7. Execution Records：理解 Graph event、Step、ModelTurn、ToolCall 和 ChildRun 如何组成可调试详情。

建议先读 [README.md](README.md)，再读 [DESIGN.md](DESIGN.md)，最后用 [API_EXAMPLES.md](API_EXAMPLES.md) 和 [docs/REAL_AGENT_ACCEPTANCE.md](docs/REAL_AGENT_ACCEPTANCE.md) 做真实验收。

## 第一阶段：Template / Publish

先看：

- `FuncAgentTemplate`
- `FuncAgentStep`
- `ToolChoicePolicy`
- `FuncAgentTemplateService`
- `FuncAgentTemplateController`

要理解的问题：

- 一个 Func-Agent 模板由哪些字段构成？
- 为什么模板要拆成多个 Step？
- `allowedToolKeys` 和 `requiredToolKeys` 有什么区别？
- `toolChoicePolicy` 如何影响步骤验收？

建议操作：

1. 打开 `/templates`。
2. 创建一个两步模板。
3. 查看模板详情中的步骤顺序、工具白名单和策略。
4. 看 `FuncAgentTemplateServiceTests`。

学习重点：模板只是定义，不负责执行。

## 第一阶段补充：理解发布工具

再看：

- `PublishedFuncAgent`
- `PublishedFuncAgentService`
- `PublishController`

要理解的问题：

- 模板和发布工具有什么区别？
- 为什么执行入口使用 `serviceGroup + toolName`？
- 禁用发布工具后为什么不能执行？

建议操作：

1. 创建模板。
2. 发布为 `demo.apiSummary`。
3. 打开 `/published-agents` 查看发布结果。
4. 禁用该工具，再尝试执行。

学习重点：发布层把模板定义变成可调用能力。

## 第二阶段：ToolCallback

看：

- `ToolRegistry`
- `BuiltinToolCallbacks`
- `AgentToolCallbackRegistry`
- `ToolExecutionPolicy`
- `RecordingToolCallback`
- `ToolKeyMapper`

要理解的问题：

- 工具如何从业务方法暴露为 Spring AI `ToolCallback`？
- `allowedToolKeys` 如何限制模型可见工具？
- 禁用工具如何在执行前被拒绝？
- `RecordingToolCallback` 如何写入 `ToolCallRecord`？

学习重点：工具调用不是文本解析，而是 Spring AI 原生 ToolCallback 流程。

## 第三阶段：Graph State

再看：

- `AgentExecutionContext`
- `ExecutionContextFactory`
- `InvocationSnapshot`
- `RequestSource`
- `GraphStateFactory`
- `GraphStateKeys`

要理解的问题：

- `runId`、`rootRunId`、`parentRunId`、`currentRunId` 有什么区别？
- `InvocationSnapshot` 为什么在提交时创建？
- `inputParams` 如何保留？
- `previousStepResults` 如何在步骤间传递？
- `finished` 和 `finalResult` 什么时候设置？

建议操作：

1. 执行一个同步任务。
2. 打开详情页面。
3. 对照 `ExecutionContextFactoryTests` 和 `RunSubmissionService` 看上下文字段如何初始化。

学习重点：调用快照让 PENDING run 可以被同步、异步和子 Agent 路径统一执行。

## 第四阶段：StepAgent

再看：

- `AgentInstructionBuilder`
- `AgentRuntimeProperties`
- `ModelCallPolicy`
- `StepAgentFactory`
- `AgentWorkStationAgentFactory`

要理解的问题：

- 用户输入为什么进入 `UserMessage` 而不是 system rules？
- step `modelName` 为空时如何使用默认模型？
- 不在允许列表中的模型为什么会被拒绝？
- 模型轮次和工具调用预算在哪里检查？

学习重点：StepAgent 是真实模型调用边界，也是 prompt、安全策略和工具策略的交汇点。

## 第五阶段：GraphRunExecutor

再看：

- `ExecutorFacadeService`
- `RunSubmissionService`
- `GraphRunExecutor`
- `GraphAsyncRunExecutor`
- `AgentWorkStationGraphCompiler`
- `StepNodeFactory`

要理解的问题：

- 为什么同步和异步入口都先创建 PENDING run？
- 为什么正式主路径只有 `GraphRunExecutor`？
- 模板步骤如何变成 Graph node？
- `terminateTool` 如何提前结束 Graph？

建议操作：

1. 调用 `/api/executor/executeByToolNameSync`。
2. 调用 `/api/executor/executeByToolNameAsync`，轮询详情直到完成。
3. 看 `RealGraphWorkflowIT` 和 `RealTerminateIT`。

学习重点：入口差异只在提交和等待方式，执行内核一致。

## 第六阶段：FuncAgentToolCallback

再看：

- `FuncAgentToolCallback`
- `ChildRunSubmissionService`
- `RunDepthPolicy`
- `RunDepthPolicyTests`
- `RealFuncAgentToolIT`

要理解的问题：

- 已发布 Func-Agent 如何作为工具暴露？
- child run 如何继承 rootRunId 和 runDepth？
- 如何防止无限子 Agent 调用和直接递归？
- 父 `ToolCallRecord` 如何记录 childRunId？

建议操作：

1. 执行 `demo.parentCalcReporter`。
2. 打开 `/runs/{runId}`。
3. 对照 `childRuns` 和父工具调用记录。

学习重点：Func-Agent 工具调用让 Agent 能组合 Agent，但必须受深度和递归策略约束。

## 第七阶段：Execution Records

再看：

- `ExecutionRecorder`
- `RunDetailQueryService`
- `AgentRun`
- `StepRunRecord`
- `ModelTurnRecord`
- `ToolCallRecord`
- `GraphEventRecord`

要理解的问题：

- 为什么要同时记录 Graph 事件、Step、模型轮次和工具调用？
- 工具失败、Step 失败、Run 失败分别写在哪里？
- 页面详情如何从数据库查询出来？
- parent run 和 child run 如何关联？

建议操作：

1. 执行一个示例工具。
2. 打开 `/runs/{runId}`。
3. 对照详情 API 查看 `graphEvents`、`modelTurns`、`toolCalls` 和 `childRuns`。
4. 看 `ExecutionRecorderTests`。

学习重点：执行记录让 Agent 工作站比普通 ChatBot 更可调试。

## 第八阶段：对照 Lynxe 类项目

| 学习项目 | Lynxe 类概念 |
| --- | --- |
| `FuncAgentTemplate` | Func-Agent 配置 / 模板 |
| `PublishedFuncAgent` | 发布后的服务或工具 |
| `AgentExecutionContext` / `InvocationSnapshot` | ExecutionContext |
| `GraphRunExecutor` | Workflow / Graph Runtime |
| `StepAgentFactory` | Agent 执行单元 |
| `AgentToolCallbackRegistry` | 工具注册与白名单 |
| `ExecutionRecorder` | 执行轨迹 / 调试记录 |

需要注意的简化点：

- 本项目只做顺序步骤，不做复杂 DAG 编辑器。
- 本项目异步执行基于 Spring `@Async`，不做分布式任务调度。
- 本项目没有多租户、权限、审计、配额、任务恢复等生产能力。

## 迁移说明

早期版本保留过 mock LLM 和手写 Agent 循环，便于在没有真实模型 key 的情况下演示 Think-Act-Tool。阶段 15 已删除这条旧路径，因为它无法验证真实模型工具调用，且会让学习者误解当前架构。

现在的验收标准是：真实 DashScope key、Spring AI 原生 ToolCallback、Graph Runtime、真实 `ToolCallRecord`。非 LLM 逻辑仍可用普通单元测试或 MockMvc 测试。

## 建议练习

1. 新建一个“会议纪要助手”模板，并发布为 `meeting.minutes`。
2. 给某一步配置 `REQUIRED_ALL` 和一个必需工具，观察工具调用记录。
3. 调用异步执行接口，轮询详情直到 `COMPLETED`。
4. 执行 `demo.parentCalcReporter`，查看父子 Run 关系。
5. 在 H2 Console 中查看 `agent_run`、`graph_event_record`、`model_turn_record`、`tool_call_record`。
