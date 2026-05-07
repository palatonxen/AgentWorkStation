# AgentWorkStation 从零开始学习文档

本文面向第一次接触本项目的人，目标不是只会启动应用，而是能完整理解项目为什么这样设计、每条主链路如何运行、改动时应该先看哪里、最后能独立扩展一个新的 Func-Agent 能力。

如果你只想快速跑起来，先读第 1 章到第 3 章。如果你想完全掌握项目，请按章节顺序学习并完成每章练习。

## 0. 项目一句话

AgentWorkStation 是一个基于 Spring Boot 的 Java Agent 学习工作站。它把一个 AI 能力抽象为 Func-Agent 模板，模板由多个 Step 组成；模板发布后变成可调用工具；运行时通过 Spring AI Alibaba Graph Runtime 编排步骤，并通过 Spring AI 原生 ToolCallback 调用真实工具，最后把 Run、Step、模型轮次、工具调用和 Graph 事件全部记录到 H2 数据库。

核心价值：

- 学习 Func-Agent 的定义、发布、执行和观测。
- 学习 Spring AI 原生 ToolCallback 调用链。
- 学习 Graph Runtime 如何把多步骤 Agent 串起来。
- 学习父子 Agent 调用、运行边界、工具白名单和执行记录。

## 1. 技术栈和先修知识

### 1.1 技术栈

项目主要使用：

- Java 17
- Maven
- Spring Boot 3.3.0
- Spring Web
- Spring Data JPA
- Thymeleaf
- H2 Database
- Spring AI
- Spring AI Alibaba DashScope
- Spring AI Alibaba Agent Framework
- Spring AI Alibaba Graph Core

对应依赖在 `pom.xml`。

### 1.2 必备先修知识

学习本项目前，建议先具备：

- 能读懂 Java class、record、enum、注解和依赖注入。
- 理解 Spring Boot Controller、Service、Repository 的基本分层。
- 理解 JPA Entity 和 Repository 的基本用法。
- 理解 HTTP API、JSON 请求和响应。
- 理解大模型工具调用的基本概念：模型返回 tool call，程序执行工具，再把工具结果回填给模型。

如果这些还不熟，仍然可以学习本项目，但建议把每章练习做慢一点。

## 2. 先把项目跑起来

### 2.1 配置 DashScope API Key

应用和真实 Agent 测试需要 DashScope API Key：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
```

配置项 `agent-workstation.llm.require-api-key` 默认为 `true`。如果没有配置 API Key，应用启动会快速失败。

### 2.2 启动应用

当前 `src/main/resources/application.yml` 中的默认端口是 `18099`：

```powershell
mvn spring-boot:run
```

启动后访问：

```text
http://localhost:18099
```

常用页面：

```text
http://localhost:18099/templates
http://localhost:18099/published-agents
http://localhost:18099/runs/new
http://localhost:18099/h2-console
```

H2 连接信息：

```text
JDBC URL: jdbc:h2:file:./data/agent-workstation-db
User Name: sa
Password:
```

### 2.3 示例数据

当前配置中 `agent-workstation.init-sample-data` 默认从环境变量读取，未设置时为 `true`：

```yaml
agent-workstation:
  init-sample-data: ${AGENT_WORKSTATION_INIT_SAMPLE_DATA:true}
```

启动后会初始化示例 Func-Agent，例如：

- `math.calcAnalysis`：计算分析，要求调用计算器工具。
- `writing.articleSummary`：文章摘要。
- `demo.parentCalcReporter`：父 Agent 调用子 Agent，演示 child run。

## 3. 先建立全局地图

### 3.1 一次执行的完整链路

先记住这条主链路，后面所有代码都围绕它展开：

```text
页面 / API
  -> Template / Publish / Executor Controller
  -> ExecutorFacadeService
  -> RunSubmissionService
  -> GraphRunExecutor / GraphAsyncRunExecutor
  -> AgentWorkStationGraphCompiler
  -> StepNodeFactory
  -> StepAgentFactory
  -> ChatModel + ToolCallingManager
  -> RecordingToolCallback
  -> ExecutionRecorder
  -> H2 / JPA
```

一句话解释：

用户调用某个已发布的 Func-Agent，系统先创建一条 PENDING run，再把模板编译成 Graph，每个 Graph node 执行一个 StepAgent。StepAgent 调用真实模型，模型可以发起工具调用，工具调用被记录，最终结果和运行轨迹落库。

### 3.2 包职责总览

先按包建立直觉：

| 包 | 职责 | 学习重点 |
| --- | --- | --- |
| `template` | 管理 Func-Agent 模板和步骤 | 模板是能力定义，不直接执行 |
| `publish` | 把模板发布成可调用工具 | `serviceGroup + toolName` 是调用入口 |
| `executor` | 创建 run、同步执行、异步执行、子 run 执行 | 正式执行内核是 `GraphRunExecutor` |
| `graph` | 把模板编译成 Graph 并执行 node | Step 顺序、Graph state、final node |
| `agentframework` | 单 Step Agent 执行模型和工具轮次 | prompt 边界、模型白名单、工具调用预算 |
| `tool` | 内置工具业务逻辑 | 计算器、Markdown、JSON、终止工具等 |
| `tooling` | 把工具包装成 ToolCallback | 白名单、模型工具名映射、调用记录 |
| `runtime` | 执行上下文和调用快照 | `InvocationSnapshot` 固化一次调用 |
| `recorder` | 运行轨迹持久化和详情查询 | Run、Step、ModelTurn、ToolCall、GraphEvent |
| `web` | 页面入口和开发聊天入口 | Thymeleaf 页面导航 |
| `config` | 配置、API Key 校验、异步线程、ChatModel | 启动和外部模型连接 |
| `sample` | 示例数据初始化 | 快速体验主链路 |

## 4. 第一阶段：理解模板和发布

### 4.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/template/FuncAgentTemplate.java
src/main/java/com/example/agentworkstation/template/FuncAgentStep.java
src/main/java/com/example/agentworkstation/template/ToolChoicePolicy.java
src/main/java/com/example/agentworkstation/template/FuncAgentTemplateService.java
src/main/java/com/example/agentworkstation/template/FuncAgentTemplateController.java
src/main/java/com/example/agentworkstation/publish/PublishedFuncAgent.java
src/main/java/com/example/agentworkstation/publish/PublishedFuncAgentService.java
src/main/java/com/example/agentworkstation/publish/PublishController.java
```

### 4.2 你要掌握的概念

Func-Agent 模板描述一个 AI 能力。模板本身不等于工具，也不等于一次执行。

模板的关键字段：

- 模板名称和描述：方便人理解。
- Step 列表：定义多步骤执行顺序。
- Step instruction：每一步的系统指令来源。
- `allowedToolKeys`：该步骤允许模型看到和调用哪些工具。
- `requiredToolKeys`：策略要求必须调用哪些工具。
- `toolChoicePolicy`：步骤工具调用验收策略。
- `outputContractJson`：步骤输出契约，帮助约束输出格式。

发布层负责把模板变成工具：

```text
FuncAgentTemplate
  -> PublishedFuncAgent
  -> serviceGroup + toolName
```

例如 `math.calcAnalysis` 表示：

```text
serviceGroup = math
toolName = calcAnalysis
```

### 4.3 ToolChoicePolicy 怎么理解

| 策略 | 含义 | 适用场景 |
| --- | --- | --- |
| `AUTO` | 模型可按需调用允许工具 | 普通文本生成或可选工具 |
| `REQUIRED_ANY` | 必须成功调用 required tools 中至少一个 | 至少要查一次资料或算一次 |
| `REQUIRED_ALL` | 必须成功调用所有 required tools | 必须同时完成多个工具动作 |
| `FORBIDDEN` | 不能调用任何工具 | 纯文本整理或安全隔离步骤 |
| `TERMINATE_REQUIRED` | 必须成功调用可终止工具 | 需要用 `terminateTool` 明确结束 |

关键点：策略验收基于真实 `ToolCallRecord`，不是相信模型文本里说“我调用了工具”。

### 4.4 动手练习

1. 打开 `/templates`，创建一个两步模板。
2. 第一步允许 `builtin.observationTool`，策略设为 `AUTO`。
3. 第二步允许 `builtin.terminateTool`，策略设为 `TERMINATE_REQUIRED`。
4. 发布成 `demo.twoStepStudy`。
5. 禁用发布工具，再尝试执行，理解发布层的启停控制。

### 4.5 本阶段验收

你应该能回答：

- 模板和发布工具有什么区别？
- 为什么执行入口不是模板 id，而是 `serviceGroup + toolName`？
- Step 为什么需要独立的工具白名单？
- `allowedToolKeys` 和 `requiredToolKeys` 有什么区别？

## 5. 第二阶段：理解执行入口

### 5.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/executor/ExecutorController.java
src/main/java/com/example/agentworkstation/executor/ExecutorFacadeService.java
src/main/java/com/example/agentworkstation/executor/RunSubmissionService.java
src/main/java/com/example/agentworkstation/executor/GraphRunExecutor.java
src/main/java/com/example/agentworkstation/executor/GraphAsyncRunExecutor.java
src/main/java/com/example/agentworkstation/executor/RunRecoveryService.java
```

### 5.2 API 入口

正式执行 API：

```text
POST /api/executor/executeByToolNameSync
POST /api/executor/executeByToolNameAsync
GET  /api/executor/details/{runId}
```

同步执行返回最终结果。异步执行先返回 run id，后台继续执行，用户再通过详情接口查询。

### 5.3 为什么先创建 PENDING run

同步、异步、子 Agent 都先创建一条 PENDING run。这样做有几个好处：

- 每次执行从一开始就有唯一 run id。
- 即使执行失败，也能记录失败状态。
- 异步任务可以从已保存的 invocation snapshot 恢复上下文。
- 父子 Agent 可以通过 root run、parent run、child run 串起来。

### 5.4 GraphRunExecutor 的职责

`GraphRunExecutor` 是正式执行内核。它负责：

1. 根据 run id 找到 `AgentRun`。
2. 恢复 `InvocationSnapshot`。
3. 找到本次 run 对应的模板。
4. 校验 step 数量等预算。
5. 编译模板为 Graph。
6. 创建初始 Graph state。
7. 调用 Graph Runtime。
8. 从最终 state 判断 run 成功或失败。

### 5.5 动手练习

用同步接口执行示例工具：

```powershell
curl.exe -s -X POST "http://localhost:18099/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "请精确计算 (12 + 8) * 3 / 5，并简要解释结果。",
    "inputParams": {
      "expression": "(12 + 8) * 3 / 5"
    },
    "requestSource": "TEST"
  }'
```

然后打开详情：

```text
http://localhost:18099/api/executor/details/{runId}
```

### 5.6 本阶段验收

你应该能回答：

- 同步和异步执行的差异在哪里？
- 为什么两者最终都走 Graph 执行？
- run id 是什么时候创建的？
- 失败时错误信息写在哪里？

## 6. 第三阶段：理解 Graph Runtime

### 6.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/graph/AgentWorkStationGraphCompiler.java
src/main/java/com/example/agentworkstation/graph/CompiledTemplateGraph.java
src/main/java/com/example/agentworkstation/graph/TemplateGraphDefinition.java
src/main/java/com/example/agentworkstation/graph/GraphRuntimeAdapter.java
src/main/java/com/example/agentworkstation/graph/GraphStateFactory.java
src/main/java/com/example/agentworkstation/graph/GraphStateKeys.java
src/main/java/com/example/agentworkstation/graph/StepNodeFactory.java
```

### 6.2 模板如何变成 Graph

模板中的 Step 按 `stepOrder` 排序，每个 Step 会变成一个 Graph node，最后追加一个 final node。

概念上是：

```text
Template
  step 1 -> node 1
  step 2 -> node 2
  step 3 -> node 3
  final  -> final node
```

### 6.3 Graph State 是什么

Graph state 是步骤之间传递上下文的唯一载体。关键 key 包括：

- `runId`
- `rootRunId`
- `parentRunId`
- `currentRunId`
- `runDepth`
- `requestSource`
- `userInput`
- `inputParams`
- `stepResults`
- `messages`
- `finished`
- `finalResult`
- `error`

Step node 不直接改全局对象，而是返回 state delta，由 Graph Runtime 合并。

### 6.4 StepNodeFactory 做什么

`StepNodeFactory` 是 Graph 和 StepAgent 的连接点。它负责：

- 记录 Graph node 开始事件。
- 如果前序步骤已经设置 `finished=true`，跳过后续步骤。
- 创建 `StepRunRecord`。
- 调用 `StepAgentFactory` 执行单步。
- 校验 `ToolChoicePolicy`。
- 写回 `stepResults`、`messages`、`finalResult`。
- 如果 `terminateTool` 被调用，写回 `finished=true`。
- 记录 Graph node 完成或失败事件。

### 6.5 动手练习

执行一个多步骤模板，然后在详情里观察：

- `graphEvents` 的 node 顺序。
- 每个 Step 的输入和输出。
- `stepResults` 如何被后续步骤看到。
- `terminateTool` 调用后是否还有后续 Step 被跳过。

### 6.6 本阶段验收

你应该能回答：

- 为什么本项目用 Graph 编排 Step？
- `InvocationSnapshot` 如何变成 Graph 初始 state？
- `finished` 和 `finalResult` 分别由谁设置？
- Step 之间如何传递结果？

## 7. 第四阶段：理解单步 Agent 和模型调用

### 7.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/agentframework/AgentInstructionBuilder.java
src/main/java/com/example/agentworkstation/agentframework/AgentRuntimeProperties.java
src/main/java/com/example/agentworkstation/agentframework/ModelCallPolicy.java
src/main/java/com/example/agentworkstation/agentframework/AgentWorkStationAgentFactory.java
src/main/java/com/example/agentworkstation/agentframework/StepAgentFactory.java
```

### 7.2 StepAgentFactory 是项目核心

`StepAgentFactory` 负责单个 Step 的真实模型执行。它不是简单调用一次模型，而是管理完整的 tool calling 轮次：

```text
构造 SystemMessage + UserMessage
  -> 绑定当前 Step 允许的 ToolCallback
  -> 调用 ChatModel
  -> 如果模型返回 tool calls
  -> 校验工具是否允许
  -> 执行工具
  -> 把工具结果回填给模型
  -> 直到模型给最终文本或达到最大轮次
```

### 7.3 Prompt 安全边界

本项目把模板指令放入 `SystemMessage`，把用户输入放入 `UserMessage`。

这点很重要：

- 模板 step instruction 是系统侧规则。
- 用户输入是任务内容。
- 不把用户输入拼进系统规则，降低用户输入改写运行边界的风险。

### 7.4 模型和预算边界

相关配置在 `application.yml`：

```yaml
agent-workstation:
  llm:
    require-api-key: true
    default-model: qwen-plus
    allowed-models: qwen-plus
  graph:
    max-run-depth: 3
    max-step-count: 20
    max-total-model-calls: 20
    max-total-tool-calls: 30
```

边界含义：

- `allowed-models`：Step 只能使用白名单模型。
- `max-step-count`：模板最多允许多少 Step。
- `max-total-model-calls`：一次 run 最多多少次模型调用。
- `max-total-tool-calls`：一次 run 最多多少次工具调用。
- `max-run-depth`：父子 Agent 最大调用深度。

### 7.5 本阶段验收

你应该能回答：

- 为什么工具调用要循环多轮？
- `internalToolExecutionEnabled(false)` 的意义是什么？
- 模型请求工具前后分别记录了什么？
- 超过模型调用预算或工具调用预算会发生什么？

## 8. 第五阶段：理解工具系统

### 8.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/tool/ToolRegistry.java
src/main/java/com/example/agentworkstation/tool/CalculatorTools.java
src/main/java/com/example/agentworkstation/tool/MarkdownTools.java
src/main/java/com/example/agentworkstation/tool/JsonTools.java
src/main/java/com/example/agentworkstation/tool/ObservationTools.java
src/main/java/com/example/agentworkstation/tool/TerminateTools.java
src/main/java/com/example/agentworkstation/tooling/BuiltinToolCallbacks.java
src/main/java/com/example/agentworkstation/tooling/AgentToolCallbackRegistry.java
src/main/java/com/example/agentworkstation/tooling/AgentToolCallbackResolver.java
src/main/java/com/example/agentworkstation/tooling/RecordingToolCallback.java
src/main/java/com/example/agentworkstation/tooling/ToolExecutionPolicy.java
src/main/java/com/example/agentworkstation/tooling/ToolKeyMapper.java
```

### 8.2 内置工具

当前内置工具：

| Tool Key | 用途 |
| --- | --- |
| `builtin.observationTool` | 记录可见观察 |
| `builtin.markdownTool` | 生成小型 Markdown 文档 |
| `builtin.extractJsonTool` | 从文本提取 JSON |
| `builtin.calculatorTool` | 安全计算算术表达式 |
| `builtin.terminateTool` | 返回最终答案并终止 Graph |
| `builtin.callFuncAgentTool` | 调用另一个已发布 Func-Agent |

### 8.3 Tool Key 和模型工具名

业务侧使用稳定的 tool key，例如：

```text
builtin.calculatorTool
```

模型侧看到的是 ToolCallback 的工具名。`ToolKeyMapper` 负责映射，`AgentToolCallbackRegistry` 负责通过 tool key 找到对应 ToolCallback。

这样做的原因：

- 业务配置可以使用清晰稳定的 key。
- 模型工具名可以满足模型和 Spring AI 的命名限制。
- 记录时可以同时保存业务 tool key 和模型工具名。

### 8.4 RecordingToolCallback

`RecordingToolCallback` 是工具观测的关键。它包装真实工具，不改变工具业务逻辑，只负责：

- 工具调用前记录参数。
- 工具成功后记录结果、耗时、状态。
- 工具失败后记录错误。
- 对 `terminateTool` 标记 terminable。
- 对 `callFuncAgentTool` 关联 child run id。

### 8.5 动手练习：新增一个简单工具

建议按这个顺序扩展：

1. 在 `tool` 包新增工具业务类。
2. 给工具定义稳定 `TOOL_KEY`。
3. 在 `BuiltinToolCallbacks` 里注册 `FunctionToolCallback`。
4. 确认 `AgentToolCallbackRegistryTests` 覆盖新工具。
5. 创建模板时把新工具加入 Step 的 `allowedToolKeys`。
6. 执行后在详情页确认 `ToolCallRecord`。

### 8.6 本阶段验收

你应该能回答：

- 工具白名单在哪里生效？
- 如果模型请求了未允许的工具，会发生什么？
- 为什么策略校验不能只看模型文本？
- 新增工具至少要改哪些文件？

## 9. 第六阶段：理解父子 Agent 调用

### 9.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/tooling/FuncAgentToolCallback.java
src/main/java/com/example/agentworkstation/executor/ChildRunSubmissionService.java
src/main/java/com/example/agentworkstation/runtime/RunDepthPolicy.java
src/test/java/com/example/agentworkstation/runtime/RunDepthPolicyTests.java
src/test/java/com/example/agentworkstation/integration/RealFuncAgentToolIT.java
```

### 9.2 父子调用链路

父 Agent 把已发布 Func-Agent 当作工具调用：

```text
Parent StepAgent
  -> builtin.callFuncAgentTool
  -> ChildRunSubmissionService
  -> GraphRunExecutor(childRunId)
  -> Child AgentRun
  -> ToolCallRecord.childRunId
  -> RunDetailResponse.childRuns
```

### 9.3 为什么需要深度策略

Agent 调 Agent 很强，但也容易失控。本项目通过 `RunDepthPolicy` 控制：

- 最大调用深度。
- 防止直接递归。
- 子 run 继承 root run 信息。
- 父工具调用记录绑定 child run id。

### 9.4 动手练习

执行示例：

```text
demo.parentCalcReporter
```

然后查看详情：

```text
http://localhost:18099/runs/{runId}
```

重点看：

- 父 run 的工具调用记录。
- `callFuncAgentTool` 的参数和结果。
- 父 `ToolCallRecord.childRunId`。
- 详情响应中的 `childRuns`。
- child run 的 rootRunId 是否与父 run 一致。

### 9.5 本阶段验收

你应该能回答：

- 子 Agent 是否走另一套执行器？
- child run 的 parentRunId 和 rootRunId 如何设置？
- 直接递归为什么危险？
- 父 run 如何知道子 run 的结果？

## 10. 第七阶段：理解运行记录和可观测性

### 10.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/recorder/AgentRun.java
src/main/java/com/example/agentworkstation/recorder/StepRunRecord.java
src/main/java/com/example/agentworkstation/recorder/ModelTurnRecord.java
src/main/java/com/example/agentworkstation/recorder/ToolCallRecord.java
src/main/java/com/example/agentworkstation/recorder/GraphEventRecord.java
src/main/java/com/example/agentworkstation/recorder/ExecutionRecorder.java
src/main/java/com/example/agentworkstation/recorder/RunDetailQueryService.java
```

### 10.2 记录模型

一次运行由多类记录组成：

| 记录 | 说明 |
| --- | --- |
| `AgentRun` | 一次完整执行，保存状态、输入、发布信息、最终结果、错误 |
| `StepRunRecord` | 一个 Step 的开始、结束、输入、输出、错误 |
| `ModelTurnRecord` | 一轮模型调用的输入消息、输出摘要、tool call 标记、token 使用 |
| `ToolCallRecord` | 一次工具调用的参数、结果、状态、耗时、错误、child run |
| `GraphEventRecord` | Graph 编译、node 执行、跳过、失败等事件 |

### 10.3 为什么记录这么细

普通 ChatBot 往往只保存最终回答。本项目的目标是学习和调试 Agent，因此必须能回答：

- 哪个 Step 出错？
- 模型第几轮请求了工具？
- 模型请求的工具是否在白名单里？
- 工具参数是什么？
- 工具结果是什么？
- 为什么 Graph 提前结束？
- 子 Agent 是谁触发的？

### 10.4 动手练习

执行任意工具后，同时从三个入口观察：

1. 页面 `/runs/{runId}`。
2. API `/api/executor/details/{runId}`。
3. H2 Console 中的表。

建议重点查看：

```text
agent_run
step_run_record
model_turn_record
tool_call_record
graph_event_record
```

### 10.5 本阶段验收

你应该能回答：

- Run 失败、Step 失败、工具失败分别记录在哪里？
- 页面详情从哪个 Service 组装？
- 为什么 API 层不直接返回异常堆栈？
- 如何根据 run id 追踪一次完整执行？

## 11. 第八阶段：理解页面和前端

### 11.1 先读这些文件

```text
src/main/java/com/example/agentworkstation/web/PageController.java
src/main/resources/templates/index.html
src/main/resources/templates/templates/list.html
src/main/resources/templates/templates/new.html
src/main/resources/templates/templates/detail.html
src/main/resources/templates/published-agents/list.html
src/main/resources/templates/published-agents/new.html
src/main/resources/templates/runs/new.html
src/main/resources/templates/runs/detail.html
src/main/resources/static/app.css
src/main/resources/static/app.js
```

### 11.2 页面职责

页面层只是学习和操作入口，不承载核心执行逻辑：

- `/templates`：模板列表。
- `/templates/new`：创建模板。
- `/templates/{id}`：模板详情。
- `/published-agents`：发布工具列表。
- `/published-agents/new`：发布模板。
- `/runs/new`：发起运行。
- `/runs/{runId}`：查看运行详情。

学习页面时不要把注意力放在样式上，重点看页面如何调用 API，以及详情页如何展示运行记录。

### 11.3 本阶段验收

你应该能回答：

- 页面和 API 的边界在哪里？
- 创建模板页面最终调用哪个接口？
- 执行页面最终调用哪个接口？
- 详情页如何展示 Graph、Step、ModelTurn 和 ToolCall？

## 12. 第九阶段：理解配置和安全边界

### 12.1 先读这些文件

```text
src/main/resources/application.yml
src/main/java/com/example/agentworkstation/config/ApiKeyStartupValidator.java
src/main/java/com/example/agentworkstation/config/ChatClientConfig.java
src/main/java/com/example/agentworkstation/config/AsyncConfig.java
src/main/java/com/example/agentworkstation/runtime/ExecutionBudget.java
src/main/java/com/example/agentworkstation/tooling/ToolExecutionPolicy.java
src/main/java/com/example/agentworkstation/agentframework/ModelCallPolicy.java
```

### 12.2 主要边界

本项目的运行边界主要包括：

- API Key 必须存在。
- 模型必须在白名单中。
- Step 数量不能超过限制。
- 单次 run 的模型调用次数不能超过限制。
- 单次 run 的工具调用次数不能超过限制。
- 子 Agent 调用深度不能超过限制。
- Step 只能暴露自己的工具白名单。
- 全局 denied tools 不能被任何 Step 暴露。
- 用户输入与系统指令分离。

### 12.3 本阶段验收

你应该能回答：

- 如果没有 API Key，应用在哪里失败？
- 如果 Step 配了不允许的模型，在哪里失败？
- 如果模型请求未授权工具，在哪里失败？
- 如果子 Agent 调用过深，在哪里失败？

## 13. 第十阶段：测试体系

### 13.1 测试目录

测试都在：

```text
src/test/java/com/example/agentworkstation
```

重点测试类别：

| 测试 | 作用 |
| --- | --- |
| `FuncAgentTemplateServiceTests` | 模板创建和查询 |
| `PublishedFuncAgentServiceTests` | 发布、禁用、删除 |
| `ToolRegistryTests` | 工具注册 |
| `AgentToolCallbackRegistryTests` | ToolCallback 映射 |
| `ToolExecutionPolicyTests` | 工具白名单和 denied 策略 |
| `ModelCallPolicyTests` | 模型白名单 |
| `ExecutionBudgetTests` | 模型、工具、step 预算 |
| `RunDepthPolicyTests` | 父子 Agent 深度和递归 |
| `ExecutionRecorderTests` | 运行记录 |
| `Real*IT` | 真实 DashScope 和 Agent 集成测试 |

### 13.2 运行测试

完整测试会调用真实 DashScope：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
mvn test
```

如果只想验证非 LLM 逻辑，优先运行小范围测试，例如：

```powershell
mvn -Dtest=ToolExecutionPolicyTests test
mvn -Dtest=RunDepthPolicyTests test
mvn -Dtest=ExecutionBudgetTests test
```

### 13.3 本阶段验收

你应该能回答：

- 哪些测试会消耗模型调用额度？
- 改工具白名单时应该跑哪些测试？
- 改父子 Agent 策略时应该跑哪些测试？
- 改记录模型时应该跑哪些测试？

## 14. 完全掌握路线图

建议按 10 天节奏学习，每天目标清晰。

| 天数 | 目标 | 必做产出 |
| --- | --- | --- |
| 第 1 天 | 跑通应用和示例数据 | 能打开页面、执行 `math.calcAnalysis` |
| 第 2 天 | 掌握 Template / Publish | 创建并发布自己的模板 |
| 第 3 天 | 掌握执行入口 | 用同步和异步 API 各执行一次 |
| 第 4 天 | 掌握 Graph state | 能解释 `stepResults` 和 `finalResult` |
| 第 5 天 | 掌握 StepAgent | 能解释模型轮次和工具回填 |
| 第 6 天 | 掌握工具系统 | 新增一个简单工具并记录调用 |
| 第 7 天 | 掌握父子 Agent | 执行并解释 child run 链路 |
| 第 8 天 | 掌握运行记录 | 能从数据库追踪一次 run |
| 第 9 天 | 掌握测试 | 为一次改动补测试并跑通过 |
| 第 10 天 | 综合扩展 | 独立实现一个完整 Func-Agent 场景 |

## 15. 综合实战：实现一个会议纪要助手

目标：实现并发布一个 `meeting.minutes` Func-Agent。

### 15.1 功能要求

输入一段会议记录，输出：

- 会议主题。
- 关键结论。
- 待办事项。
- 风险和阻塞。
- Markdown 格式最终答案。

### 15.2 推荐 Step 设计

Step 1：提取结构化信息

- agentName：`meetingExtractor`
- instruction：提取主题、结论、待办、风险。
- allowedToolKeys：`builtin.extractJsonTool`
- requiredToolKeys：`builtin.extractJsonTool`
- policy：`REQUIRED_ANY`

Step 2：生成 Markdown 纪要

- agentName：`meetingWriter`
- instruction：根据前一步结果生成 Markdown。
- allowedToolKeys：`builtin.markdownTool`, `builtin.terminateTool`
- requiredToolKeys：`builtin.terminateTool`
- policy：`TERMINATE_REQUIRED`

### 15.3 你需要验证

- 模板能创建。
- 发布工具为 `meeting.minutes`。
- 同步执行能返回最终答案。
- 详情页有两个 Step。
- Step 1 有 JSON 工具调用记录。
- Step 2 有终止工具调用记录。
- finalResult 来自 `terminateTool`。

### 15.4 完成标准

你能向别人解释：

- 这个模板为什么拆成两个 Step。
- 每个 Step 为什么配置这些工具。
- 策略如何保证工具真的被调用。
- Graph 如何把 Step 1 结果传给 Step 2。
- 最终答案为什么会终止后续 Graph。

## 16. 常见问题排查

### 16.1 启动失败，提示 API Key

检查：

```powershell
$env:AI_DASHSCOPE_API_KEY
```

如果为空，设置后重新启动。

### 16.2 端口访问失败

当前配置端口是 `18099`。如果你看到旧文档写 `18080`，以 `application.yml` 为准。

### 16.3 工具没有被调用

检查：

- Step 是否把工具加入 `allowedToolKeys`。
- 策略是否要求工具调用。
- Step instruction 是否明确要求使用工具。
- 模型是否返回 native tool call，而不是普通文本。
- 详情页是否存在失败的 `ToolCallRecord`。

### 16.4 策略校验失败

常见原因：

- `REQUIRED_ANY` 但 required tools 一个都没成功调用。
- `REQUIRED_ALL` 但有 required tool 未调用。
- `FORBIDDEN` 但模型调用了工具。
- `TERMINATE_REQUIRED` 但没有成功调用 `builtin.terminateTool`。

### 16.5 子 Agent 调用失败

检查：

- 目标 Func-Agent 是否已发布并启用。
- `serviceGroup + toolName` 是否正确。
- 当前 Step 是否允许 `builtin.callFuncAgentTool`。
- 是否超过 `max-run-depth`。
- 是否触发直接递归保护。

## 17. 最终掌握检查清单

当你能完成以下事项，就基本掌握了本项目：

- 能从零启动项目并解释关键配置。
- 能创建、发布、禁用和删除 Func-Agent。
- 能用 API 同步和异步执行已发布工具。
- 能解释一次 run 从提交到完成的主链路。
- 能解释模板如何编译成 Graph。
- 能解释 Graph state 的关键字段。
- 能解释 StepAgent 的模型调用和工具调用循环。
- 能解释 ToolCallback 如何注册、解析、执行和记录。
- 能解释 `terminateTool` 如何结束 Graph。
- 能解释父子 Func-Agent 调用链路。
- 能从详情页和 H2 数据库追踪一次执行。
- 能新增一个内置工具。
- 能新增一个完整模板并发布运行。
- 能为改动选择合适测试并跑通过。

## 18. 推荐读码顺序总表

如果你只想按文件顺序读代码，使用这个顺序：

```text
1. pom.xml
2. src/main/resources/application.yml
3. src/main/java/com/example/agentworkstation/AgentWorkStationApplication.java
4. template/*
5. publish/*
6. executor/ExecutorController.java
7. executor/ExecutorFacadeService.java
8. executor/RunSubmissionService.java
9. runtime/InvocationSnapshot.java
10. runtime/ExecutionContextFactory.java
11. executor/GraphRunExecutor.java
12. graph/AgentWorkStationGraphCompiler.java
13. graph/GraphStateFactory.java
14. graph/StepNodeFactory.java
15. agentframework/StepAgentFactory.java
16. tooling/BuiltinToolCallbacks.java
17. tooling/AgentToolCallbackRegistry.java
18. tooling/RecordingToolCallback.java
19. tool/*
20. tooling/FuncAgentToolCallback.java
21. executor/ChildRunSubmissionService.java
22. runtime/RunDepthPolicy.java
23. recorder/ExecutionRecorder.java
24. recorder/RunDetailQueryService.java
25. web/PageController.java
26. src/main/resources/templates/*
27. src/test/java/com/example/agentworkstation/*
```

## 19. 不要误解的几个点

- 这个项目是单体应用，不是分布式 Agent 平台。
- 模板只是定义，发布后才是可调用工具。
- 工具调用不是文本解析，而是 Spring AI 原生 ToolCallback。
- 策略校验基于真实工具记录，不基于模型自述。
- 同步、异步、子 Agent 最终共用 Graph 执行内核。
- `terminateTool` 是显式终止信号，不只是普通文本回答。
- 页面只是操作入口，核心逻辑在后端服务和 Graph 执行链路。

## 20. 学习完成后的下一步

掌握本项目后，可以继续做这些扩展：

- 增加更多真实业务工具，例如 HTTP 查询、文件解析、数据库查询。
- 增加模板版本管理。
- 增加 Graph checkpoint 恢复能力的页面化展示。
- 增加更细的工具权限策略。
- 增加多模型配置和模型选择策略。
- 增加运行对比和评测报告。
- 增加更完整的前端可视化执行时间线。
