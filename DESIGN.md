# AgentWorkStation 设计说明

本文说明当前代码实现的核心结构。阶段 15 之后，项目只有一条正式执行内核：Spring AI Alibaba Graph Runtime。

## 总体架构

```text
页面 / API
  -> Template / Publish / Executor Controller
  -> ExecutorFacadeService
  -> RunSubmissionService
  -> GraphRunExecutor / GraphAsyncRunExecutor
  -> AgentWorkStationGraphCompiler
  -> StepNodeFactory
  -> StepAgentFactory
  -> Spring AI native ToolCallback / ToolCallingManager
  -> RecordingToolCallback
  -> ExecutionRecorder
  -> H2 / JPA
```

系统是单体 Spring Boot 应用，不是分布式平台。所有模块都运行在一个进程内。

## 核心模块

### template

`template` 包负责 Func-Agent 模板管理。核心类包括：

- `FuncAgentTemplate`
- `FuncAgentStep`
- `ToolChoicePolicy`
- `FuncAgentTemplateService`
- `FuncAgentTemplateController`

模板描述一个可执行 AI 能力，步骤描述每个 Agent 子任务。每个步骤可以配置 `allowedToolKeys`、`requiredToolKeys`、`toolChoicePolicy` 和 `outputContractJson`，用于控制真实工具调用和步骤输出。

### publish

`publish` 包负责把模板发布成可调用工具。发布后通过 `serviceGroup + toolName` 定位模板，例如：

```text
math.calcAnalysis
writing.articleSummary
demo.parentCalcReporter
```

发布工具也可以被 `builtin.callFuncAgentTool` 作为子 Agent 调用。

### runtime

`runtime` 包负责执行上下文和调用快照：

- `AgentExecutionContext`
- `ExecutionContextFactory`
- `InvocationSnapshot`
- `RunDepthPolicy`
- `RequestSource`

`InvocationSnapshot` 在提交运行时固化输入、上下文和发布信息，Graph 执行器再从快照恢复运行状态。

### executor

`executor` 包提供唯一正式执行入口：

- `ExecutorController`
- `ExecutorFacadeService`
- `RunSubmissionService`
- `GraphRunExecutor`
- `GraphAsyncRunExecutor`
- `ChildRunSubmissionService`
- `RunRecoveryService`

同步执行提交 PENDING run 后调用 `GraphRunExecutor` 并等待完成。异步执行提交 PENDING run 后通过 `GraphAsyncRunExecutor` 在后台调用同一套 Graph Runtime。旧同步/异步执行器已经删除。

### graph

`graph` 包负责把模板编译并执行为 Graph：

- `AgentWorkStationGraphCompiler`
- `StepNodeFactory`
- `GraphRuntimeAdapter`
- `GraphStateFactory`
- `GraphStateKeys`

Graph 按 `stepOrder` 编排步骤。每个 step node 调用 `StepAgentFactory`，并在状态中维护 `finalResult`、`finished` 和前序步骤结果。`terminateTool` 成功后会设置结束状态并跳过后续步骤。

#### Template -> Graph 编译

`AgentWorkStationGraphCompiler` 将 `FuncAgentTemplate.steps` 按 `stepOrder` 排序，为每个 step 创建稳定的 graph node id，并把 final node 接到步骤链尾。编译结果 `CompiledTemplateGraph` 同时携带 graph 定义和可执行 Graph Runtime 对象，供 `GraphRunExecutor` 统一执行。

#### Graph State

`GraphStateFactory` 从 `InvocationSnapshot` 创建初始 state。关键 state key 包括：

- `runId`、`rootRunId`、`parentRunId`、`currentRunId`
- `runDepth`
- `userInput`
- `inputParams`
- `stepResults`
- `messages`
- `finished`
- `finalResult`
- `error`

Step node 只通过 state delta 写回结果，因此同步、异步和子 Agent 路径都能使用同一套状态模型。

### agentframework

`agentframework` 包是当前单步骤 Agent 的实现层：

- `AgentInstructionBuilder`
- `AgentWorkStationAgentFactory`
- `StepAgentFactory`
- `AgentInvocationResult`
- `AgentRuntimeProperties`

它基于 Spring AI 的原生 tool calling 能力执行模型轮次：模型返回 tool calls，`ToolCallingManager` 执行工具，`RecordingToolCallback` 记录真实工具调用，再把工具结果回填给模型直到步骤完成或达到轮次限制。

#### StepAgent / Agent Framework

`StepAgentFactory` 为每个 `FuncAgentStep` 构造 system instruction、解析 step 模型名、绑定允许工具，并用 `AgentWorkStationAgentFactory` 创建底层 ReactAgent。实际执行时仍由项目代码控制模型轮次、预算校验、工具执行和记录写入，避免把运行边界交给模型自由发挥。

### tooling 和 tool

`tool` 包实现内置工具，`tooling` 包把工具暴露为 Spring AI `ToolCallback` 并负责白名单解析和记录包装。

关键类：

- `ToolRegistry`
- `AgentToolCallbackRegistry`
- `RecordingToolCallback`
- `BuiltinToolCallbacks`
- `FuncAgentToolCallback`
- `ToolKeyMapper`

内置工具包括：

- `builtin.observationTool`
- `builtin.markdownTool`
- `builtin.extractJsonTool`
- `builtin.calculatorTool`
- `builtin.terminateTool`
- `builtin.callFuncAgentTool`

#### ToolCallback 工具系统

工具主路径是 Spring AI 原生 `ToolCallback`：

1. `BuiltinToolCallbacks` 注册内置工具方法。
2. `AgentToolCallbackRegistry` 按 `toolKey` 和模型可见工具名建立映射。
3. `ToolExecutionPolicy` 校验 step 白名单和禁用工具。
4. `RecordingToolCallback` 包裹真实工具，在调用前后写入 `ToolCallRecord`。
5. `ToolCallingManager` 执行模型返回的 native tool calls。

### recorder

`recorder` 包负责执行轨迹持久化：

- `AgentRun`
- `StepRunRecord`
- `ThinkActRecord`
- `ModelTurnRecord`
- `ToolCallRecord`
- `GraphEventRecord`
- `ExecutionRecorder`
- `RunDetailQueryService`

详情查询返回 Run、调用快照、Graph 事件、Step、模型轮次、工具调用、子 Run、最终结果和错误信息。

#### Execution Recorder

`ExecutionRecorder` 是所有运行轨迹的写入口。Graph node、模型轮次、工具调用、Step 成败和 Run 成败都通过它落库。API 层只返回结构化错误响应，不返回堆栈；完整异常留在应用日志中。

## 执行流程

```text
1. 用户创建 FuncAgentTemplate
2. 用户将模板发布成 PublishedFuncAgent
3. 用户通过 serviceGroup + toolName 发起同步或异步执行
4. RunSubmissionService 创建 invocation snapshot 和 PENDING AgentRun
5. ExecutorFacadeService 调用 GraphRunExecutor 或 GraphAsyncRunExecutor
6. GraphRunExecutor 读取模板和 invocation snapshot
7. AgentWorkStationGraphCompiler 编译步骤 Graph
8. StepNodeFactory 为每个步骤创建 Graph node
9. StepAgentFactory 使用真实模型和原生 ToolCallback 执行步骤
10. RecordingToolCallback 和 ExecutionRecorder 记录模型轮次、工具调用、Graph 事件
11. terminateTool、步骤结束或策略校验决定 run 完成或失败
12. 用户通过详情接口或页面查看 Graph/Step/ModelTurn/ToolCall/ChildRun
```

## 数据模型重点

`AgentRun` 保存一次运行的根标识、父子关系、模板和发布信息、状态、输入、调用快照、最终结果和错误。

`StepRunRecord` 保存每个步骤的输入、输出、状态和错误。

`ModelTurnRecord` 保存真实模型轮次、是否产生工具调用和模型输出摘要。

`ToolCallRecord` 保存真实工具调用的 tool key、模型工具名、参数、结果、状态、耗时、错误、是否 terminable 和 child run id。

`GraphEventRecord` 保存 Graph 编译、节点开始、节点结束、跳过、失败等事件。

## 工具策略

每个 `FuncAgentStep` 支持：

- `allowedToolKeys`
- `requiredToolKeys`
- `toolChoicePolicy`
- `outputContractJson`

策略含义：

- `AUTO`：模型可按需调用允许工具。
- `REQUIRED_ANY`：必须调用 required tools 中至少一个。
- `REQUIRED_ALL`：必须调用所有 required tools。
- `FORBIDDEN`：不能调用工具。
- `TERMINATE_REQUIRED`：必须调用 terminable 工具完成步骤。

策略校验基于真实 `ToolCallRecord`，不是基于模型文本。

## 子 Agent 调用

`builtin.callFuncAgentTool` 可以通过 `serviceGroup + toolName` 调用已发布 Func-Agent。它会创建 child `AgentRun`，同步走 `GraphRunExecutor`，并把 child run id 写回父 `ToolCallRecord`。`RunDepthPolicy` 默认限制深度为 3，并防止直接递归。

调用链如下：

```text
Parent StepAgent
  -> builtin.callFuncAgentTool
  -> ChildRunSubmissionService
  -> GraphRunExecutor(childRunId)
  -> ToolCallRecord.childRunId
  -> RunDetailResponse.childRuns
```

## 迁移说明

旧版本曾有手写 Agent 循环和 mock LLM 路径，用于早期教学演示。阶段 15 删除这些旧类，是因为项目的正式目标已经变为真实 DashScope + Spring AI 原生 ToolCallback + Graph Runtime：

- mock LLM 无法验证真实模型是否会发起工具调用。
- 文本协议式工具调用容易让学习者误以为工具调用是普通文本解析。
- 两套执行内核会让页面、测试和文档出现不一致。
- Graph Runtime 已覆盖同步、异步、终止、工具策略和父子 Func-Agent 调用。

因此当前主执行路径唯一：`ExecutorFacadeService -> GraphRunExecutor -> AgentWorkStationGraphCompiler -> StepAgentFactory`。

## 与 Lynxe 概念映射

| Lynxe 类概念 | 本项目对应实现 | 说明 |
| --- | --- | --- |
| Func-Agent 模板 | `FuncAgentTemplate` | 描述可执行 AI 能力 |
| Agent 步骤 | `FuncAgentStep` | 顺序步骤，由 Graph node 执行 |
| 发布为服务 / 工具 | `PublishedFuncAgent` | 用 `serviceGroup + toolName` 调用 |
| ExecutionContext | `AgentExecutionContext` / `InvocationSnapshot` | 保存运行时上下文和提交快照 |
| Agent Runtime | `StepAgentFactory` | 基于真实模型和原生 ToolCallback |
| Workflow Runtime | `GraphRunExecutor` | 唯一正式执行内核 |
| Tool Registry | `AgentToolCallbackRegistry` | ToolCallback 注册、白名单和解析 |
| Tool Calling | `ToolCallingManager` / `RecordingToolCallback` | 原生工具调用和记录 |
| 执行轨迹 | `AgentRun` / `StepRunRecord` / `ModelTurnRecord` / `ToolCallRecord` / `GraphEventRecord` | 持久化详情 |
| 异步执行 | `GraphAsyncRunExecutor` | 基于 `@Async`，执行同一套 Graph Runtime |
