# Mini-Lynxe Workstation v2 设计说明

本文说明当前代码实现的核心结构，帮助学习者理解这个项目如何以较小规模复现 Lynxe 类 Agent 工作站的关键概念。

## 总体架构

```text
页面 / API
  -> Template / Publish / Executor Controller
  -> Service 层
  -> AgentOrchestrator
  -> MiniDynamicAgent
  -> LlmClientPort
  -> ToolCallDispatcher
  -> ToolRegistry / 内置工具
  -> ExecutionRecorder
  -> H2 / JPA
```

系统是单体应用，不是分布式平台。所有模块都运行在一个 Spring Boot 进程内。

## 核心模块说明

### template

`template` 包负责 Func-Agent 模板管理。

核心类：

- `FuncAgentTemplate`
- `FuncAgentStep`
- `FuncAgentTemplateService`
- `FuncAgentTemplateController`

模板描述一个可执行 AI 功能，步骤描述每个 Agent 子任务。每个步骤有自己的 `allowedToolKeys`，用于限制当前步骤可调用的工具。

### publish

`publish` 包负责把模板发布成可调用工具。

核心类：

- `PublishedFuncAgent`
- `PublishedFuncAgentService`
- `PublishController`

发布后通过 `serviceGroup + toolName` 定位一个模板，例如：

```text
writing.articleSummary
math.calcAnalysis
```

### runtime

`runtime` 包负责执行上下文。

核心类：

- `MiniExecutionContext`
- `ExecutionContextFactory`
- `RequestSource`

上下文在 Run、Step、Agent、Tool 之间传递，保存本次执行的输入、参数、模板信息、发布工具信息和前序步骤结果。

### executor

`executor` 包提供执行入口。

核心类：

- `ExecutorController`
- `ExecutorFacadeService`
- `SyncRunExecutor`
- `AsyncRunExecutor`

同步执行会等待执行完成并返回结果。异步执行会立即返回 `runId`，之后通过详情接口查询状态和轨迹。

### orchestration

`orchestration` 包负责多步骤编排。

核心类：

- `AgentOrchestrator`
- `MiniDynamicAgentFactory`
- `ExecutionSignalService`
- `StepExecutionResult`

编排器按 `stepOrder` 顺序执行步骤。任一步失败时，Run 失败；任一步调用 `terminateTool` 时，Run 提前完成。

### agent

`agent` 包实现单步骤 Agent 的有限轮循环。

核心类：

- `MiniDynamicAgent`
- `MiniAgentLoop`
- `MiniAgentMessageBuilder`
- `LlmClientPort`
- `RealSpringAiLlmClient`
- `ToolCallDispatcher`

这是学习版 Agent 循环，不是完整生产级 Agent 框架。

### tool

`tool` 包实现工具注册和内置工具。

核心类：

- `ToolRegistry`
- `ToolDescriptor`
- `ObservationTools`
- `MarkdownTools`
- `JsonTools`
- `CalculatorTools`
- `TerminateTools`
- `MockMcpTools`

工具通过 `toolKey` 在模板步骤中白名单化，例如 `builtin.calculatorTool`。

### recorder

`recorder` 包负责执行轨迹持久化。

核心类：

- `AgentRun`
- `StepRunRecord`
- `ThinkActRecord`
- `ToolCallRecord`
- `ExecutionRecorder`
- `RunDetailQueryService`

详情查询返回 `Run -> Steps -> ThinkActs -> ToolCalls` 树。

### exception

`exception` 包负责统一 API 错误响应。

核心类：

- `GlobalExceptionHandler`
- `ErrorResponse`
- `NotFoundException`
- `BadRequestException`
- `ToolNotAllowedException`
- `ToolNotFoundException`
- `ExecutionFailedException`

前端不会收到完整堆栈，详细异常写入日志。

## 执行流程

```text
1. 用户创建 FuncAgentTemplate
2. 用户将模板发布成 PublishedFuncAgent
3. 用户通过 serviceGroup + toolName 发起执行
4. ExecutorFacadeService 创建 PENDING AgentRun
5. SyncRunExecutor 或 AsyncRunExecutor 执行 runId
6. AgentOrchestrator 读取模板步骤
7. 每个步骤启动 MiniDynamicAgent
8. MiniDynamicAgent 调用 LlmClientPort
9. 如果模型请求工具，ToolCallDispatcher 校验白名单并执行工具
10. ExecutionRecorder 记录 Run、Step、ThinkAct、ToolCall
11. terminateTool 或最后一步产生 finalResult
12. 用户通过详情接口或页面查看执行树
```

## 数据模型

### FuncAgentTemplate

模板主表，保存：

- `id`
- `name`
- `description`
- `outputSpec`
- `maxStepsPerAgent`
- 创建和更新时间

### FuncAgentStep

模板步骤，保存：

- `stepOrder`
- `agentName`
- `instruction`
- `modelName`
- `expectedOutput`
- `allowedToolKeys`

### PublishedFuncAgent

发布工具，保存：

- `templateId`
- `serviceGroup`
- `toolName`
- `description`
- `parameterSchemaJson`
- `enabled`

`serviceGroup + toolName` 必须唯一。

### AgentRun

一次执行，保存：

- `rootRunId`
- `parentRunId`
- `currentRunId`
- `runDepth`
- `templateId`
- `publishedAgentId`
- `serviceGroup`
- `toolName`
- `status`
- `userInput`
- `inputParamsJson`
- `finalResult`
- `errorMessage`

### StepRunRecord

一次步骤执行，保存：

- `runId`
- `stepOrder`
- `agentName`
- `instruction`
- `agentInput`
- `stepResult`
- `status`
- `errorMessage`

### ThinkActRecord

一次 Agent 轮次，保存：

- `runId`
- `stepRunId`
- `roundIndex`
- `modelInput`
- `modelOutput`
- `actionType`
- `actionSummary`
- `observation`
- `status`

### ToolCallRecord

一次工具调用，保存：

- `runId`
- `stepRunId`
- `thinkActRecordId`
- `toolKey`
- `serviceGroup`
- `toolName`
- `argumentsJson`
- `resultJson`
- `errorMessage`
- `terminable`

## MiniExecutionContext 设计

`MiniExecutionContext` 是一次执行的运行时上下文。

它保存：

- Run 标识：`runId`、`rootRunId`、`parentRunId`、`currentRunId`
- 调用来源：`requestSource`
- 模板信息：`templateId`、`templateName`
- 发布工具信息：`publishedAgentId`、`serviceGroup`、`toolName`
- 用户输入：`userInput`
- 入参：`inputParams`
- 运行变量：`variables`
- 前序步骤结果：`previousStepResults`
- 终止状态：`finished`、`finalResult`

当前版本只实现根上下文和顺序步骤上下文传播，不实现生产级嵌套任务恢复或分布式上下文同步。

## MiniDynamicAgent 设计

`MiniDynamicAgent` 是单步骤 Agent 的有限状态执行单元。

简化流程：

```text
for round in 1..maxStepsPerAgent:
  构造 messages
  调用 LlmClientPort
  记录 ThinkActRecord
  如果没有工具调用，返回文本结果
  如果有工具调用：
    校验工具白名单
    执行工具
    记录 ToolCallRecord
    将 observation 写回下一轮
    如果是 terminateTool，提前结束
```

当前版本的真实模型工具调用是简化协议：模型需要返回包含 `toolCall` 的 JSON，系统才会解析为工具调用。测试中使用 FakeLlmClient，不调用真实大模型。

## 工具系统设计

`ToolRegistry` 注册所有可用工具，并提供：

- 工具列表
- `toolKey` 是否存在
- `allowedToolKeys` 校验
- 根据白名单解析工具 Bean
- 当前步骤是否允许调用某工具

内置工具：

- `builtin.observationTool`：记录观察结果
- `builtin.markdownTool`：生成 Markdown 文本
- `builtin.extractJsonTool`：提取 JSON 片段
- `builtin.calculatorTool`：安全四则运算
- `builtin.terminateTool`：结束当前工作流并给出最终答案
- `mockMcp.searchTool`：Mock MCP 搜索扩展位

`mockMcp.searchTool` 不是真实 MCP 集成，只用于展示扩展点。

## 执行记录设计

执行记录按树形结构组织：

```text
AgentRun
  StepRunRecord
    ThinkActRecord
      ToolCallRecord
```

记录目标是学习和调试，不是生产级审计系统。它重点保存可读的模型输入、模型输出、动作摘要、工具参数、工具结果和错误信息。

## 与 Lynxe 概念映射

| Lynxe 类概念 | 本项目对应实现 | 说明 |
| --- | --- | --- |
| Func-Agent 模板 | `FuncAgentTemplate` | 描述可执行 AI 能力 |
| Agent 步骤 | `FuncAgentStep` | 顺序步骤，不实现复杂 DAG |
| 发布为服务 / 工具 | `PublishedFuncAgent` | 用 `serviceGroup + toolName` 调用 |
| ExecutionContext | `MiniExecutionContext` | 保存运行时上下文和前序结果 |
| Agent Loop | `MiniDynamicAgent` | 有限轮 Think-Act-Tool 循环 |
| Tool Registry | `ToolRegistry` | 内置工具和白名单校验 |
| Tool Calling | `ToolCallDispatcher` | 简化版工具调用分发 |
| 执行轨迹 | `AgentRun` / `StepRunRecord` / `ThinkActRecord` / `ToolCallRecord` | 持久化详情树 |
| MCP | `MockMcpTools` | 仅保留 Mock 扩展位 |
| 异步执行 | `AsyncRunExecutor` | 基于 `@Async`，非分布式调度 |
