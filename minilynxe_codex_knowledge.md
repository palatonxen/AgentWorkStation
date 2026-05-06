# Mini-Lynxe Workstation v2：给 Codex 的项目知识文档

> 用途：本文件用于在 Codex 开始开发 Mini-Lynxe Workstation v2 前，帮助 Codex 先理解项目背景、核心概念、架构边界、领域术语、关键不变量和高风险实现点。  
> 注意：本文件不是开发任务清单，也不是逐步实现 Prompt。开发任务请另见 Codex Prompt 文档。本文件的目标是提升 Codex 后续编码时的准确率、一致性和可维护性。

---

## 0. 给 Codex 的阅读要求

在开始修改代码前，请先完整阅读本知识文档，并将其作为本项目的领域上下文。

开发时必须优先遵守以下原则：

1. **不要把本项目做成通用 ChatBot。** 本项目是一个学习版 Func-Agent 工作站。
2. **不要追求生产级复杂度。** 项目目标是小而完整，能体现 Lynxe 核心思想即可。
3. **不要引入复杂前端框架。** 前端使用 Thymeleaf + 原生 HTML + 少量 JavaScript。
4. **不要过早实现 MCP、浏览器自动化、复杂文件系统、多租户、权限系统、DAG 并行执行。** 这些都不是当前版本目标。
5. **所有核心执行过程都必须可追踪。** Run、Step、ThinkAct、ToolCall 都要有记录。
6. **工具调用必须经过白名单校验。** 模型请求未授权工具时，后端不能执行。
7. **Agent 执行必须有最大轮次限制。** 防止无限循环。
8. **不要记录模型私密推理链。** ThinkActRecord 记录可展示的模型输出、动作摘要、工具调用与观察结果，不记录隐藏思维链。
9. **保持代码清晰、模块边界清楚、适合学习。** 宁可简单明确，不要抽象过度。
10. **每个阶段完成后都要运行测试或至少编译检查。** 若无法运行，也要说明原因。

---

## 1. 项目背景

### 1.1 原项目 Lynxe 的学习难点

Lynxe 是一个基于 Java / Spring AI Alibaba 的复杂 Agent 工作站项目，包含 Func-Agent、多步骤执行、工具调用、执行记录、前端工作台、MCP、文件上下文、会话记忆、异步任务、服务发布等能力。

对于学习者而言，直接阅读和复刻原项目成本很高，容易被以下复杂度淹没：

- 多模块工程结构
- 大量前后端交互
- 动态工具体系
- MCP 集成
- 文件系统上下文
- 异步执行与状态管理
- Agent 多轮推理与工具调用
- 执行轨迹记录与可视化
- 计划 / 子计划 / 工具调用之间的层级关系

因此，本项目不是复制 Lynxe 源码，而是重新实现一个足够小的学习版。

### 1.2 Mini-Lynxe Workstation v2 的定位

Mini-Lynxe Workstation v2 是一个学习项目，目标是以较少代码实现 Lynxe 的核心思想：

```text
Func-Agent 模板化
+ 发布为工具/服务
+ 按 toolName 调用
+ 异步执行
+ ExecutionContext 上下文传播
+ 多步骤 Agent 编排
+ 步骤级工具白名单
+ 单步骤 Agent 有限轮工具调用循环
+ 执行轨迹持久化
+ 简易页面可视化
```

它不是生产级 Agent 平台。

更准确地说，它是：

```text
一个适合学习 Lynxe 核心架构思想的 Spring Boot 单体应用
```

---

## 2. 项目一句话定义

Mini-Lynxe Workstation v2 是一个简化版 Java Func-Agent 工作站：用户可以创建 Func-Agent 模板，将模板发布为可调用工具，通过同步或异步接口执行该工具；系统会为每次执行创建上下文，按步骤驱动轻量动态 Agent 调用模型与工具，并记录完整 Think-Act-Tool 执行轨迹。

---

## 3. 核心学习目标

Codex 在开发时要始终围绕这些学习目标取舍功能。

完成本项目后，学习者应能解释并演示：

1. Func-Agent Template 是什么。
2. PublishedFuncAgent 为什么存在。
3. 为什么要通过 `serviceGroup + toolName` 调用一个 Func-Agent。
4. MiniExecutionContext 解决了什么问题。
5. rootRunId、parentRunId、currentRunId 的含义。
6. 异步执行为什么比同步执行更贴近真实 Agent 工作站。
7. AgentOrchestrator 如何顺序编排多个步骤。
8. MiniDynamicAgent 为什么不是简单的一次 `ChatClient.call()`。
9. Tool Calling 中模型和应用分别负责什么。
10. 工具白名单如何约束模型行为。
11. terminateTool 如何结束工作流。
12. ThinkActRecord 和 ToolCallRecord 分别记录什么。
13. 如何通过执行详情页面观察一次 Agent 工作流的执行过程。

---

## 4. 项目的边界

### 4.1 当前版本必须实现

当前版本必须实现：

- Spring Boot 3.x 单体应用
- H2 + JPA 持久化
- Spring AI ChatClient 接入
- Spring AI Alibaba DashScope 接入
- FuncAgentTemplate 模板管理
- FuncAgentStep 步骤管理
- PublishedFuncAgent 发布工具管理
- ToolRegistry 工具注册
- 工具白名单过滤
- MiniExecutionContext 执行上下文
- 同步执行接口
- 异步执行接口
- AgentOrchestrator 多步骤编排
- MiniDynamicAgent 有限轮执行循环
- terminateTool 终止机制
- AgentRun、StepRunRecord、ThinkActRecord、ToolCallRecord 持久化
- 执行详情查询接口
- Thymeleaf 简易页面

### 4.2 当前版本明确不实现

当前版本不要实现：

- 真实 MCP 集成
- 真实浏览器自动化
- 复杂文件上传和文件系统工具
- 任意 Shell 执行工具
- 任意 HTTP 请求工具
- 多租户和用户权限系统
- 复杂 Token 压缩
- DAG 并行工作流
- 复杂任务暂停、恢复、快照系统
- Agent 市场
- 工具市场
- 多模型动态管理后台
- Vue / React 前端工作台
- 外部服务网关注册中心

### 4.3 可以保留扩展位

允许保留轻量扩展位，但不要实现复杂逻辑：

- MockMcpTools
- MockFileContext
- SubFuncAgentTool，占位即可
- conversationId 字段，占位或极简实现即可
- uploadKey 字段，占位即可
- requestSource 字段，必须实现枚举但无需复杂行为

---

## 5. 总体架构理解

### 5.1 分层架构

项目采用简单清晰的分层架构：

```text
Browser UI
  ↓
Controller 层
  ↓
Application Service 层
  ↓
Agent Runtime 层
  ↓
Spring AI / Tool Calling
  ↓
JPA Repository
  ↓
H2 Database
```

### 5.2 主要模块

推荐包结构：

```text
com.example.minilynxe
├── config
├── template
├── publish
├── runtime
├── executor
├── orchestration
├── agent
├── tool
├── recorder
└── web
```

### 5.3 模块职责

| 模块 | 职责 |
|---|---|
| config | Spring AI、异步线程池、Jackson 等配置 |
| template | Func-Agent 模板与步骤管理 |
| publish | 将模板发布为可调用工具 |
| runtime | 执行上下文与请求来源管理 |
| executor | 同步 / 异步执行入口 |
| orchestration | 多步骤工作流编排 |
| agent | 单步骤 MiniDynamicAgent 执行循环 |
| tool | 工具注册、解析、调用、白名单 |
| recorder | 执行记录持久化与查询 |
| web | Thymeleaf 页面控制器 |

---

## 6. 领域概念速查

### 6.1 FuncAgentTemplate

FuncAgentTemplate 是一个可复用的 AI 工作流模板。

它描述：

- 模板名称
- 模板说明
- 输出规范
- 每个 Agent 最大执行轮次
- 多个步骤 FuncAgentStep

它本身不是外部可调用工具。它只是“能力设计”。

### 6.2 FuncAgentStep

FuncAgentStep 是模板中的一个步骤。

它描述：

- 第几步
- 当前步骤 Agent 名称
- 当前步骤指令
- 当前步骤期望输出
- 当前步骤使用的模型名
- 当前步骤允许使用的工具列表

每个步骤都由一个 MiniDynamicAgent 执行。

### 6.3 PublishedFuncAgent

PublishedFuncAgent 是被发布出来的可调用能力。

它将模板绑定为：

```text
serviceGroup + toolName
```

例如：

```text
writing.articleSummary
math.calculateAnalysis
```

调用入口不应直接依赖 templateId，而应优先通过 `serviceGroup + toolName` 找到已发布工具，再找到对应模板。

### 6.4 MiniExecutionContext

MiniExecutionContext 是一次执行的上下文对象。

它不是简单 Prompt 字符串，而是贯穿 Run、Step、Agent、Tool 的工程上下文。

它包含：

- runId
- rootRunId
- parentRunId
- currentRunId
- templateId
- publishedAgentId
- serviceGroup
- toolName
- toolCallId
- requestSource
- conversationId
- uploadKey
- runDepth
- userInput
- inputParams
- variables
- previousStepResults
- finished
- finalResult

开发时要避免把上下文都塞进一个 `StringBuilder`。可以构造 Prompt，但源数据应来自 MiniExecutionContext。

### 6.5 AgentRun

AgentRun 表示一次 Func-Agent 执行。

它是执行详情树的根记录。

状态包括：

```text
PENDING -> RUNNING -> COMPLETED
PENDING -> RUNNING -> FAILED
```

也可以预留：

```text
WAITING, CANCELLED
```

### 6.6 StepRunRecord

StepRunRecord 表示一次步骤执行。

每个 FuncAgentStep 执行时创建一个 StepRunRecord。

它记录：

- stepOrder
- agentName
- instruction
- modelName
- agentInput
- stepResult
- status
- errorMessage

### 6.7 ThinkActRecord

ThinkActRecord 表示 MiniDynamicAgent 某一轮执行记录。

一轮通常对应：

```text
模型输入
模型输出
动作类型
动作摘要
工具观察结果
```

注意：它不记录模型隐藏思维链。

### 6.8 ToolCallRecord

ToolCallRecord 表示一次工具调用记录。

它必须能关联到：

- runId
- stepRunId
- thinkActRecordId
- toolKey
- serviceGroup
- toolName
- argumentsJson
- resultJson
- errorMessage

### 6.9 MiniDynamicAgent

MiniDynamicAgent 是执行单个步骤的轻量 Agent。

它不是一个独立服务，也不是复杂框架。

它的职责是：

```text
在有限轮次内调用模型
根据模型请求调用工具
将工具结果作为 observation 回填
最终生成步骤结果或通过 terminateTool 结束工作流
```

### 6.10 terminateTool

terminateTool 是一个特殊工具。

当模型调用 terminateTool 时：

- 标记当前 run finished
- 保存 finalResult
- Orchestrator 停止后续步骤
- AgentRun 状态变为 COMPLETED

### 6.11 serviceGroup + toolName

所有工具建议使用统一 key：

```text
serviceGroup.toolName
```

例如：

```text
builtin.observationTool
builtin.markdownTool
builtin.extractJsonTool
builtin.calculatorTool
builtin.terminateTool
mockMcp.searchTool
```

不要混用太多格式。

---

## 7. 核心执行链路

### 7.1 异步执行主链路

异步执行是推荐主路径。

```text
POST /api/executor/executeByToolNameAsync
↓
ExecutorController 接收请求
↓
ExecutorFacadeService 校验 serviceGroup + toolName
↓
PublishedFuncAgentService 查找已发布工具
↓
FuncAgentTemplateService 加载模板
↓
ExecutionContextFactory 创建 MiniExecutionContext
↓
ExecutionRecorder 创建 AgentRun，状态 PENDING
↓
AsyncRunExecutor 后台提交任务
↓
立即返回 runId
↓
后台调用 AgentOrchestrator
↓
AgentRun 状态变为 RUNNING
↓
按模板步骤顺序执行
↓
每个步骤创建 StepRunRecord
↓
每个步骤启动 MiniDynamicAgent
↓
MiniDynamicAgent 每轮创建 ThinkActRecord
↓
若调用工具，创建 ToolCallRecord
↓
步骤完成，记录 stepResult
↓
若 terminateTool 被调用，提前结束
↓
全部完成后 AgentRun 状态变为 COMPLETED
```

### 7.2 同步执行主链路

同步执行主要用于学习、调试和测试。

```text
POST /api/executor/executeByToolNameSync
↓
执行相同准备流程
↓
直接调用 AgentOrchestrator
↓
等待完成
↓
返回 finalResult
```

### 7.3 查询详情链路

```text
GET /api/executor/details/{runId}
↓
读取 AgentRun
↓
读取 StepRunRecord 列表
↓
按 stepRunId 读取 ThinkActRecord
↓
按 thinkActRecordId 读取 ToolCallRecord
↓
组装成树状 JSON
```

---

## 8. 核心不变量

以下不变量必须在代码中尽量保持。

### 8.1 Run 不变量

1. 每次执行必须有一个唯一 runId。
2. 根执行中：

```text
rootRunId = runId
currentRunId = runId
parentRunId = null
runDepth = 0
```

3. AgentRun 创建后初始状态为 PENDING。
4. 后台执行开始时状态改为 RUNNING。
5. 成功完成时状态改为 COMPLETED。
6. 失败时状态改为 FAILED，并保存 errorMessage。
7. finalResult 只应在完成时写入。

### 8.2 Step 不变量

1. 每执行一个 FuncAgentStep，必须创建一个 StepRunRecord。
2. StepRunRecord 必须关联 runId。
3. StepRunRecord 必须保存 instruction 快照。
4. 步骤执行成功必须保存 stepResult。
5. 步骤失败必须保存 errorMessage，并导致 AgentRun 失败。

### 8.3 ThinkAct 不变量

1. MiniDynamicAgent 每一轮模型调用应创建一个 ThinkActRecord。
2. ThinkActRecord 必须关联 runId 和 stepRunId。
3. roundIndex 从 1 开始递增。
4. 不记录隐藏思维链。
5. actionSummary 应是短文本摘要，而不是完整内部推理。

### 8.4 ToolCall 不变量

1. 每次实际执行工具，必须创建 ToolCallRecord。
2. ToolCallRecord 必须关联 runId、stepRunId。
3. 若能关联 ThinkActRecord，则必须设置 thinkActRecordId。
4. 工具执行前必须检查白名单。
5. 未授权工具不得执行。
6. 工具异常必须记录 errorMessage。

### 8.5 工具白名单不变量

每个步骤只能使用该步骤配置的 allowedToolKeys。

即使模型请求调用未授权工具，也不能执行。

正确行为可以是：

- 返回工具拒绝 observation，让模型继续
- 或直接让当前步骤失败

为了学习项目简单，建议第一版直接让步骤失败，并记录错误。

### 8.6 Agent 循环不变量

1. 每个 MiniDynamicAgent 必须有 maxStepsPerAgent。
2. 超过最大轮次必须停止。
3. terminateTool 被调用时必须停止后续步骤。
4. 如果模型没有工具调用，模型输出可作为当前步骤结果。
5. 如果工具调用后没有终止，工具结果应作为 observation 进入下一轮。

---

## 9. 重要实现建议

### 9.1 先做清晰实体，再做复杂执行

不要一开始就写复杂 Agent 循环。

推荐顺序：

```text
实体与 Repository
↓
模板 API
↓
发布 API
↓
工具注册
↓
执行记录
↓
同步执行
↓
异步执行
↓
MiniDynamicAgent 循环
↓
页面
```

### 9.2 第一版 MiniDynamicAgent 可以简化

如果 Spring AI 当前版本对工具调用结果不方便解析，第一版可以采用较简单方式：

- 使用 Spring AI `.tools(...)` 让框架自动执行工具
- 工具内部通过 ToolContext 记录 ToolCallRecord
- MiniDynamicAgent 每轮调用一次 ChatClient
- 若 ExecutionSignalService 检测到 terminate，则结束

后续再增强显式 ToolCallDispatcher。

### 9.3 不要滥用抽象

学习项目不需要复杂接口体系。

可以保留关键接口：

- ToolRegistry
- ExecutionRecorder
- RunDetailQueryService

但不需要为每个 Service 都创建接口。

### 9.4 DTO 要清晰

不要直接把 JPA Entity 暴露给前端。

建议每个 Controller 使用 DTO：

- CreateTemplateRequest
- TemplateResponse
- PublishAgentRequest
- PublishedAgentResponse
- ExecuteToolRequest
- RunSubmitResponse
- RunResultResponse
- RunDetailResponse

### 9.5 时间字段统一

所有记录建议包含：

```text
createdAt / startedAt / finishedAt / updatedAt
```

至少 Run、Step、ThinkAct、ToolCall 应有 startedAt / finishedAt。

### 9.6 JSON 字段处理

对于 inputParams、argumentsJson、resultJson，可以第一版直接存 String。

使用 ObjectMapper 统一序列化：

```java
objectMapper.writeValueAsString(value)
```

避免到处手写 JSON 字符串。

### 9.7 ID 生成

学习项目可以统一使用：

```java
UUID.randomUUID().toString()
```

不要引入复杂雪花算法。

---

## 10. Prompt 与消息构造知识

### 10.1 Prompt 不应散落在代码中

建议先用 Java 文本块实现，后续可外部化。

集中在：

```text
MiniAgentMessageBuilder
```

### 10.2 System Prompt 的职责

System Prompt 应告诉模型：

- 当前是 Func-Agent 工作流中的步骤 Agent
- 当前 Agent 名称
- 当前步骤任务
- 当前步骤期望输出
- 只能使用提供的工具
- 工具调用结果会作为 observation 返回
- 完成最终答案时调用 terminateTool
- 不输出隐藏推理链

### 10.3 User Prompt 的职责

User Prompt 应包含：

- 用户原始输入
- 输入参数
- 前序步骤结果
- 当前执行上下文摘要
- 当前步骤要求

### 10.4 不要把用户输入拼进系统规则

用户输入应放在 user message 或上下文区域，不要拼进 system rules。

---

## 11. 工具系统知识

### 11.1 Spring AI Tool Calling 的关键点

在 Tool Calling 中，模型不会真的执行 Java 方法。模型只产生工具调用请求，应用侧负责实际执行工具，并将工具结果反馈给模型。

学习项目要体现这个边界：

```text
模型决定是否需要工具
后端校验工具是否允许
后端执行工具
后端记录工具调用
工具结果进入后续上下文
```

### 11.2 内置工具建议

第一版建议实现这些工具：

| toolKey | 说明 |
|---|---|
| builtin.observationTool | 记录可展示观察或步骤摘要 |
| builtin.markdownTool | 格式化 Markdown 报告 |
| builtin.extractJsonTool | 简单结构化 JSON 包装 |
| builtin.calculatorTool | 简单四则运算 |
| builtin.terminateTool | 结束工作流并返回最终答案 |
| mockMcp.searchTool | Mock 搜索结果 |

### 11.3 calculatorTool 不要是假实现

calculatorTool 至少应支持简单表达式，例如：

```text
1 + 2 * 3
```

为了安全，不要使用危险脚本执行。可以实现极简解析器，或仅支持非常简单的四则运算。

### 11.4 observationTool 命名原因

不要叫 thinkTool。

原因：

- thinkTool 容易误导为记录模型私密思维链
- observationTool 更准确，表示可展示观察结果或步骤摘要

### 11.5 terminateTool 是特殊工具

terminateTool 调用时必须：

1. 从 ToolContext 获取 runId。
2. 将 run 标记为 finished。
3. 保存 finalResult。
4. 记录 ToolCallRecord。
5. 让 Orchestrator 停止后续步骤。

---

## 12. 异步执行知识

### 12.1 为什么必须有异步执行

Agent 工作流可能耗时较长。

异步执行可以让 API 立即返回 runId，前端通过轮询查看状态。

这更接近真实 Agent 工作站体验。

### 12.2 第一版异步实现方式

可以使用：

```java
@EnableAsync
@Async
ThreadPoolTaskExecutor
CompletableFuture
```

### 12.3 异步执行状态变化

推荐状态流转：

```text
PENDING -> RUNNING -> COMPLETED
PENDING -> RUNNING -> FAILED
```

### 12.4 不要承诺后台以外的复杂能力

第一版不需要：

- 暂停
- 恢复
- 取消
- 重试
- 分布式队列
- 任务锁

可以预留状态，但不要实现复杂逻辑。

---

## 13. 页面知识

### 13.1 页面目标

页面不是重点，不要做复杂 UI。

页面只用于学习和观察执行过程。

### 13.2 必要页面

建议页面：

- 首页 `/`
- 模板列表 `/templates`
- 创建模板 `/templates/new`
- 发布工具列表 `/published-agents`
- 发布工具 `/published-agents/new`
- 执行工具 `/runs/new`
- 执行详情 `/runs/{runId}`

### 13.3 执行详情页最重要

执行详情页要能看到：

- Run 概览
- 输入内容
- 每个 Step
- 每个 ThinkAct Round
- 每个 ToolCall
- 最终结果

这页是学习项目的关键展示页面。

---

## 14. 测试知识

### 14.1 单元测试重点

必须优先测试：

- ToolRegistry 注册与过滤
- PublishedFuncAgent 查找
- ExecutionContextFactory 创建上下文
- ExecutionRecorder 创建和更新记录
- terminateTool 设置信号
- calculatorTool 简单计算

### 14.2 集成测试重点

集成测试应覆盖：

- 创建模板
- 发布工具
- 同步执行
- 异步执行
- 查询详情
- 工具白名单拒绝
- terminateTool 提前结束

### 14.3 可以使用 Mock ChatClient

为降低测试成本，可以对 ChatClient 或 MiniDynamicAgent 做 Mock。

不要让所有测试依赖真实 DashScope API Key。

真实模型调用可以作为手动测试。

---

## 15. 常见错误与规避

### 15.1 错误：把项目写成普通 ChatBot

规避：所有执行都应围绕 Template、PublishedAgent、Run、Step、ToolCall。

### 15.2 错误：直接通过 templateId 执行所有任务

规避：主执行入口应通过 `serviceGroup + toolName` 查 PublishedFuncAgent。

### 15.3 错误：没有 ExecutionContext

规避：不要只用字符串拼 Prompt。必须创建 MiniExecutionContext 并传递。

### 15.4 错误：工具白名单只在 Prompt 中声明

规避：白名单必须在后端强校验。Prompt 规则不等于安全控制。

### 15.5 错误：ThinkActRecord 记录隐藏思维链

规避：只记录可展示模型输出、动作摘要、工具观察。

### 15.6 错误：Agent 无限循环

规避：必须有 maxStepsPerAgent。

### 15.7 错误：异步执行没有状态落库

规避：提交任务前创建 AgentRun，状态 PENDING；执行开始改 RUNNING；结束改 COMPLETED 或 FAILED。

### 15.8 错误：工具异常没有记录

规避：工具执行失败必须写 ToolCallRecord.errorMessage，并让当前步骤失败或返回错误 observation。

### 15.9 错误：JPA 懒加载导致 Controller 序列化异常

规避：Controller 返回 DTO，不直接返回 Entity。

### 15.10 错误：页面做得过重

规避：页面只服务学习，不做复杂前端架构。

---

## 16. 推荐实现优先级

如果时间有限，优先级如下：

### P0：必须完成

- Spring Boot 可启动
- H2 + JPA 可用
- 模板 CRUD
- 发布工具
- 工具注册
- 同步执行
- 执行记录
- 查询详情

### P1：强烈建议完成

- 异步执行
- MiniExecutionContext
- MiniDynamicAgent 有限轮循环
- ThinkActRecord
- terminateTool
- 工具白名单拒绝

### P2：有余力完成

- Thymeleaf 页面美化
- MockMcpTools
- MockConversationMemory
- SSE 流式输出
- SubFuncAgentTool 占位或极简实现

---

## 17. 最小可运行验收场景

### 17.1 创建模板

创建一个文章总结模板，包含 3 步：

```text
1. 主题识别 Agent
2. 观点提取 Agent
3. 报告生成 Agent
```

### 17.2 发布工具

发布为：

```text
serviceGroup = writing
toolName = articleSummary
```

### 17.3 异步执行

调用：

```http
POST /api/executor/executeByToolNameAsync
```

得到：

```json
{
  "runId": "...",
  "status": "PENDING"
}
```

### 17.4 查询详情

调用：

```http
GET /api/executor/details/{runId}
```

应看到：

- AgentRun
- 3 个 StepRunRecord
- 若干 ThinkActRecord
- 若干 ToolCallRecord
- finalResult

---

## 18. 示例数据

### 18.1 文章总结模板 JSON

```json
{
  "name": "文章总结助手",
  "description": "把长文本总结成结构化 Markdown 报告",
  "outputSpec": "输出中文 Markdown，总结主题、核心观点和行动建议。",
  "maxStepsPerAgent": 3,
  "steps": [
    {
      "stepOrder": 1,
      "agentName": "主题识别 Agent",
      "instruction": "阅读用户输入，识别文章主题和主要背景。",
      "expectedOutput": "一句话主题 + 主要背景",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.observationTool"]
    },
    {
      "stepOrder": 2,
      "agentName": "观点提取 Agent",
      "instruction": "从文章中提取 3 到 5 个核心观点，并尽量结构化。",
      "expectedOutput": "结构化核心观点列表",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.observationTool", "builtin.extractJsonTool"]
    },
    {
      "stepOrder": 3,
      "agentName": "报告生成 Agent",
      "instruction": "根据前面步骤结果生成中文 Markdown 总结报告，并结束工作流。",
      "expectedOutput": "Markdown 报告",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.markdownTool", "builtin.terminateTool"]
    }
  ]
}
```

### 18.2 发布请求 JSON

```json
{
  "templateId": "template-uuid",
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "description": "将长文章总结为结构化 Markdown 报告",
  "parameterSchemaJson": "{\"type\":\"object\",\"properties\":{\"article\":{\"type\":\"string\"}}}",
  "enabled": true
}
```

### 18.3 执行请求 JSON

```json
{
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "input": "请总结以下文章：人工智能正在改变软件开发方式……",
  "inputParams": {
    "article": "人工智能正在改变软件开发方式……"
  },
  "requestSource": "UI",
  "conversationId": "conv-demo-001"
}
```

---

## 19. 与 Lynxe 概念映射

| Lynxe 概念 | Mini-Lynxe v2 概念 |
|---|---|
| PlanTemplate | FuncAgentTemplate |
| ExecutionStep | FuncAgentStep |
| Func-Agent 发布 | PublishedFuncAgent |
| executeByToolNameAsync | `/api/executor/executeByToolNameAsync` |
| executeByToolNameSync | `/api/executor/executeByToolNameSync` |
| PlanningCoordinator | ExecutorFacadeService + AgentOrchestrator |
| ExecutionContext | MiniExecutionContext |
| PlanExecutorFactory | MiniDynamicAgentFactory，简化版 |
| DynamicToolPlanExecutor | AgentOrchestrator + MiniDynamicAgent |
| ConfigurableDynaAgent | MiniDynamicAgent |
| ToolCallbackProvider | ToolRegistry |
| TerminateTool | builtin.terminateTool |
| PlanExecutionRecord | AgentRun |
| AgentExecutionRecord | StepRunRecord |
| ThinkActRecord | ThinkActRecord |
| ActToolInfo | ToolCallRecord |
| Vue 工作台 | Thymeleaf 简易页面 |
| MCP 工具 | MockMcpTools 扩展位 |
| conversationId | MiniExecutionContext.conversationId |
| uploadKey | MiniExecutionContext.uploadKey，暂不实现真实文件 |
| rootPlanId / currentPlanId | rootRunId / currentRunId |
| subplan | v2 预留，v3 可实现 SubFuncAgentTool |

---

## 20. 代码风格要求

### 20.1 命名

- 类名清晰表达领域含义。
- 不要使用 `Manager` 泛化所有类。
- Service 类负责业务逻辑。
- Controller 只做请求响应，不写复杂业务。

### 20.2 异常

可以先使用简单自定义异常：

```text
TemplateNotFoundException
PublishedAgentNotFoundException
ToolNotAllowedException
ToolNotFoundException
RunNotFoundException
```

再用统一异常处理器返回 JSON。

### 20.3 日志

关键节点要有日志：

```text
创建模板
发布工具
提交执行
开始 Run
开始 Step
开始 ThinkAct Round
调用工具
完成 Step
完成 Run
失败原因
```

### 20.4 注释

学习项目应保留适量注释，尤其是：

- MiniExecutionContext
- MiniDynamicAgent
- ToolRegistry
- ExecutionRecorder
- AgentOrchestrator

注释要解释设计意图，不要重复代码字面意思。

---

## 21. 开发时的自检问题

每完成一个模块，Codex 应自问：

1. 这个模块是否服务于 Func-Agent 工作流，而不是普通聊天？
2. 是否保留了学习项目的小规模边界？
3. 是否把核心状态持久化了？
4. 是否有 DTO，避免直接暴露 Entity？
5. 是否有必要的测试？
6. 是否能通过编译？
7. 是否有明显循环依赖？
8. 是否把工具白名单做成后端强校验？
9. 是否避免记录隐藏思维链？
10. 是否能被执行详情页面观察？

---

## 22. 最终理解总结

请将本项目理解为：

```text
Mini-Lynxe v2 =
    模板化 AI 能力
  + 发布为工具
  + 通过 toolName 调用
  + 异步执行
  + 上下文传播
  + 多步骤编排
  + 步骤级动态 Agent
  + 工具白名单
  + terminateTool
  + ThinkAct / ToolCall 执行轨迹
  + 简易可视化工作站
```

开发时最重要的不是堆功能，而是让学习者能清晰看到：

```text
一个 AI 能力如何从模板变成可调用工具，
一次调用如何变成可追踪的多步骤 Agent 执行，
每个 Agent 如何受工具和上下文约束，
最终结果如何被记录、查询和复盘。
```

这就是 Mini-Lynxe Workstation v2 的核心价值。
