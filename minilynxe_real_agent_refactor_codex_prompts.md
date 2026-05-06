# MiniLynxe Real Agent Runtime 重构 Codex Prompt 手册

> 用途：本文件是一份可以按顺序投喂给 Codex 的开发提示词手册。
> 目标：将当前 `miniLynxe` 从“学习版 mock Agent 工作站”重构为一个 **基于 Spring AI Alibaba Agent Framework / Graph + Spring AI Tool Calling + DashScope 真实模型调用** 的可用、可扩展、可学习 Java Agent 系统。
> 仓库：`https://github.com/palatonxen/miniLynxe`
> 重要原则：不要一次性让 Codex 改完整个项目。请严格按阶段推进。每阶段完成后必须运行真实 API Key 测试或明确说明失败原因，并修复到通过后再进入下一阶段。

---

## 0. 使用方式

建议流程：

1. 在 GitHub / 本地仓库创建重构分支，例如：

```bash
git checkout -b refactor/real-agent-runtime
```

2. 将本文件保存到仓库根目录，例如：

```text
REAL_AGENT_REFACTOR_CODEX_PROMPTS.md
```

3. 第一次给 Codex 输入“全局主控 Prompt”。
4. 然后按顺序输入每个阶段 Prompt。
5. 每个阶段要求 Codex：
   - 先阅读当前代码。
   - 先输出实现计划。
   - 等确认后再改代码。
   - 改完运行测试。
   - 总结改动、风险、未完成项和下一阶段建议。
6. 不要跳阶段。不要让 Codex 一次性改完整个系统。

---

## 1. 全局主控 Prompt

下面这段请作为第一次任务直接发给 Codex。

```text
你是 miniLynxe 项目的主力重构 Agent。当前项目目标已经改变：不再是 mock 学习 Demo，而是要重构为一个基于 Spring AI Alibaba Agent Framework / Graph 的可用、可扩展、可学习 Java Agent 系统。

当前仓库：
https://github.com/palatonxen/miniLynxe

当前项目已有价值：
1. FuncAgentTemplate / FuncAgentStep 模板系统。
2. PublishedFuncAgent 发布系统。
3. serviceGroup + toolName 调用入口。
4. AgentRun / StepRunRecord / ThinkActRecord / ToolCallRecord 执行记录。
5. ToolRegistry 和工具白名单概念。
6. Thymeleaf 页面和 REST API。

但是当前实现存在重大问题：
1. 真实执行路径依赖模型输出 JSON 文本中的 toolCall 字段。
2. RealSpringAiLlmClient 只是普通 ChatClient.user(prompt).call().content()。
3. 没有使用 Spring AI 原生 ToolCallback / ToolCallingManager / ToolCallingChatOptions。
4. 没有使用 Spring AI Alibaba Agent Framework / Graph 作为 Agent Runtime。
5. 无 API Key 时有 mock fallback，会掩盖真实能力问题。
6. FakeLlmClient 测试证明的是手写状态机，不证明真实 Agent 能力。
7. SyncRunExecutor.toContext 丢失 requestSource / conversationId / uploadKey 等上下文。
8. AgentOrchestrator 用大事务包住完整 LLM/工具调用，不适合真实 Agent 系统。

新的硬性架构决策：
1. 不再使用 FakeLlmClient。
2. 不再使用 JSON toolCall 文本协议。
3. 不再使用 MiniDynamicAgent / MiniAgentLoop 作为主执行内核。
4. 所有 Agent / LLM / Tool Calling 测试必须使用真实 AI_DASHSCOPE_API_KEY。
5. 无 API Key 时应用和相关测试应 fail fast。
6. 直接引入 Spring AI Alibaba Agent Framework 和 Graph。
7. 工具调用必须使用 Spring AI ToolCallback / ToolCallingManager / ToolCallingChatOptions。
8. FuncAgentTemplate 应编译为 Graph / Agent Workflow。
9. FuncAgentStep 应成为 Graph Node / StepAgent。
10. PublishedFuncAgent 应能作为工具被其他 Agent 调用。
11. ToolContext 必须贯穿 runId/rootRunId/stepRunId/thinkActRecordId/requestSource/conversationId 等上下文。
12. 执行记录必须能观察 Run -> Graph/Node/Step -> ModelTurn -> ToolCall。

请先完整阅读当前仓库，重点关注：
- pom.xml
- src/main/resources/application.yml
- src/main/java/com/example/minilynxe/agent/RealSpringAiLlmClient.java
- src/main/java/com/example/minilynxe/agent/MiniAgentLoop.java
- src/main/java/com/example/minilynxe/agent/MiniDynamicAgent.java
- src/main/java/com/example/minilynxe/agent/MiniAgentMessageBuilder.java
- src/main/java/com/example/minilynxe/agent/ToolCallDispatcher.java
- src/main/java/com/example/minilynxe/tool/ToolRegistry.java
- src/main/java/com/example/minilynxe/orchestration/AgentOrchestrator.java
- src/main/java/com/example/minilynxe/executor/ExecutorFacadeService.java
- src/main/java/com/example/minilynxe/executor/SyncRunExecutor.java
- src/main/java/com/example/minilynxe/runtime/ExecutionContextFactory.java
- src/main/java/com/example/minilynxe/recorder/AgentRun.java
- src/main/java/com/example/minilynxe/recorder/ExecutionRecorder.java
- src/test/java/com/example/minilynxe/agent/MiniDynamicAgentTests.java

请先不要改代码。请输出一份当前代码审计报告和分阶段重构计划，必须包含：
1. 当前主执行链路图。
2. 必须删除、废弃或迁移的类。
3. 必须保留并改造的类。
4. 新增包结构。
5. Maven 依赖调整。
6. application.yml 调整。
7. Graph State 设计。
8. Template -> Graph 编译规则。
9. StepAgent / ReactAgent 构建方式。
10. ToolCallback 注册与记录方案。
11. ExecutionRecorder 改造方案。
12. 全真实 API Key 测试方案。
13. 分阶段提交计划。
14. 每阶段验收标准。

输出后等待我确认，不要直接修改代码。
```

---

## 2. 每阶段通用收尾 Prompt

每个阶段 Prompt 末尾都建议附上这段：

```text
完成后请：
1. 列出创建、修改、删除或废弃的文件。
2. 说明关键设计选择。
3. 运行必要测试。
4. 本项目要求真实 API Key 测试：如果测试涉及 Agent/LLM/Tool Calling，必须使用 AI_DASHSCOPE_API_KEY 调用真实模型，不能使用 mock/fake/stub 替代。
5. 如果测试失败，请先修复，不要绕过测试。
6. 如果因为当前 Spring AI Alibaba API 与预期不一致导致实现受阻，请阅读依赖源码或官方文档，并说明实际 API 差异与调整方案。
7. 给出下一阶段建议。
```

---

# 阶段 0：基线审计与保护分支

## 目标

在真正重构前，确认当前系统能否编译、有哪些测试、主执行链路在哪里、哪些文件必须迁移。不要改业务代码，只做审计和必要的基线记录。

## Prompt

```text
请执行阶段 0：基线审计与保护分支。

目标：
在重构前完整审计当前 miniLynxe 项目，不做业务代码修改，只输出基线报告和重构风险清单。

请执行：
1. 检查当前 Git 分支和工作区状态。
2. 如果当前分支不是重构分支，请建议创建：refactor/real-agent-runtime。
3. 阅读 pom.xml 和 application.yml。
4. 阅读当前主执行链路：
   - ExecutorFacadeService
   - SyncRunExecutor
   - AsyncRunExecutor
   - AgentOrchestrator
   - MiniDynamicAgent
   - MiniAgentLoop
   - RealSpringAiLlmClient
   - ToolCallDispatcher
   - ToolRegistry
5. 阅读当前测试目录，列出所有测试类和它们是否依赖 FakeLlmClient / mock fallback。
6. 运行：
   mvn test
7. 如果当前测试无法运行，请记录失败原因，不要绕过。

请输出基线报告：
1. 当前 Maven 依赖列表，特别是 Spring Boot、Spring AI Alibaba 版本。
2. 当前 application.yml 中与 DashScope / Agent / Tool Calling 相关配置。
3. 当前真实执行路径图。
4. 当前 mock/fake/fallback 路径图。
5. 当前测试覆盖范围。
6. 必须删除或废弃的类。
7. 必须保留的模块。
8. 第一批重构风险。

本阶段不要修改业务代码。
```

## 验收标准

```text
[ ] 输出完整基线报告
[ ] 明确当前执行链路
[ ] 明确 mock/fake/fallback 位置
[ ] 明确待删除/待保留类
[ ] mvn test 已运行并记录结果
[ ] 未做业务代码大改
```

---

# 阶段 1：依赖升级与真实 API Key 强制化

## 目标

引入 Spring AI Alibaba Agent Framework / Graph 依赖，删除“无 API Key 自动 mock fallback”的系统行为。应用启动和 Agent 测试必须依赖真实 `AI_DASHSCOPE_API_KEY`。

## Prompt

```text
请执行阶段 1：依赖升级与真实 API Key 强制化。

目标：
将项目从“可无 API Key mock 运行”改为“真实 Agent Runtime 必须使用 AI_DASHSCOPE_API_KEY”。同时引入 Spring AI Alibaba Agent Framework / Graph 依赖，为后续 Graph Runtime 重构做准备。

请先阅读当前：
- pom.xml
- application.yml
- ChatClientConfig
- DashScopeApiKeyConfiguredCondition
- RealSpringAiLlmClient
- README.md

修改要求：
1. pom.xml：
   - 保留 Java 17。
   - 保留 Spring Boot 3.x。
   - 保留 spring-ai-alibaba 版本属性，当前可继续使用 1.1.2.2，除非构建证明不可用。
   - 引入 Spring AI Alibaba Agent Framework 依赖。
   - 引入 Spring AI Alibaba Graph Core 依赖。
   - 保留 DashScope starter。
   - 如可行，使用 Spring AI Alibaba BOM 管理版本；如果当前依赖体系不支持 BOM 或构建失败，请说明原因并用显式版本。

2. application.yml：
   - 删除或调整当前对 DashScope Agent / Async Tool Calling / Graph 相关自动配置的排除。
   - 保留 DashScope chat model 配置。
   - 添加：
     mini-lynxe.llm.require-api-key=true
     mini-lynxe.llm.default-model=qwen-plus
     mini-lynxe.graph.checkpoint-enabled=true
     mini-lynxe.graph.max-run-depth=3
     mini-lynxe.graph.max-total-model-calls=20
     mini-lynxe.graph.max-total-tool-calls=30

3. 新增配置校验：
   - 创建 config/ApiKeyStartupValidator 或类似类。
   - 如果 mini-lynxe.llm.require-api-key=true 且 spring.ai.dashscope.api-key 为空，应用启动失败，并给出清晰错误：
     AI_DASHSCOPE_API_KEY is required for real Agent runtime.

4. ChatClientConfig：
   - 不再为了无 key 运行而静默跳过真实模型配置。
   - 如果官方 starter 能自动创建 ChatModel / ChatClient，优先使用官方自动配置。
   - 如果需要手动创建 DashScopeChatModel，请确保与当前依赖版本兼容。

5. RealSpringAiLlmClient：
   - 本阶段可以先不删除，但必须移除 fallbackMockResult 的使用或标记为 deprecated 且不进入主路径。
   - 禁止无 ChatClient 时返回 mock 结果。
   - 无 ChatClient 应抛出清晰异常。

6. README.md：
   - 删除“没有 DashScope API Key 时使用 mock 回退”的说法。
   - 明确说明：本项目从 real-agent-runtime 版本开始必须配置 AI_DASHSCOPE_API_KEY。

测试要求：
1. 设置 AI_DASHSCOPE_API_KEY 后运行 mvn test。
2. 如测试中还有 FakeLlmClient，可暂时保留，但记录为后续阶段必须迁移。
3. 新增一个配置测试：无 API Key 且 require-api-key=true 时启动失败或校验失败。
4. 新增一个最小真实 ChatModel smoke test：使用 API Key 调用 qwen-plus 返回非空文本。

注意：
本阶段重点是依赖和真实 API Key 强制化，不要重写整个 Agent Runtime。
```

## 验收标准

```text
[ ] pom.xml 包含 Agent Framework / Graph 依赖
[ ] application.yml 不再排除关键 Agent/ToolCalling 自动配置
[ ] 无 API Key 不再静默 mock
[ ] README 删除 mock fallback 表述
[ ] 有 API Key 时最小真实模型调用通过
[ ] mvn test 在有 AI_DASHSCOPE_API_KEY 环境下通过或给出明确失败并修复
```

---

# 阶段 2：废弃旧 Agent 内核与 JSON toolCall 协议

## 目标

把旧内核从主路径中移除：`MiniDynamicAgent`、`MiniAgentLoop`、`RealSpringAiLlmClient`、`MiniAgentMessageBuilder`、`LlmClientPort`、`LlmClientResponse`、`ToolCallRequest` 不再作为正式执行路径。

## Prompt

```text
请执行阶段 2：废弃旧 Agent 内核与 JSON toolCall 协议。

目标：
当前项目主路径依赖 MiniDynamicAgent/MiniAgentLoop/RealSpringAiLlmClient，并通过模型输出 JSON toolCall 文本来触发工具。这个机制必须从主路径中移除。

请先阅读：
- agent 包全部类
- orchestration.AgentOrchestrator
- executor.SyncRunExecutor
- 当前测试中的 MiniDynamicAgentTests

修改要求：
1. 标记废弃：
   - MiniDynamicAgent
   - MiniAgentLoop
   - RealSpringAiLlmClient
   - MiniAgentMessageBuilder
   - LlmClientPort
   - LlmClientResponse
   - ToolCallRequest
   - ToolDispatchResult
   - ToolCallDispatcher
   可先加 @Deprecated 和注释，说明仅保留到 Graph Runtime 完成迁移。

2. 禁止 JSON toolCall 主路径：
   - 删除或禁用 system prompt 中“学习版工具调用格式”。
   - 不再要求模型输出 {"toolCall":...}。
   - 如果保留旧类用于临时编译，必须确保新执行链路不会调用它。

3. 创建新的占位包：
   - graph
   - agentframework
   - tooling
   - llm

4. 新增 RealAgentRuntimeNotReadyException 或类似异常。
   - 在暂未迁移完成的执行入口中，如果调用旧主路径，应明确报错或继续旧行为但标记 deprecated。
   - 不允许静默 mock。

5. 测试调整：
   - MiniDynamicAgentTests 不再作为目标测试长期保留。
   - 本阶段可暂时将其标记为待迁移，或者调整为 legacy test。
   - 新增文档 TODO：后续阶段将删除 FakeLlmClient 测试。

注意：
本阶段不要把项目弄到完全不可编译。可以先保留旧类，但必须从文档和代码注释中明确：旧内核不是目标运行时。
```

## 验收标准

```text
[ ] 旧 Agent 内核被明确标记 deprecated 或从主路径断开
[ ] system prompt 中不再鼓励 JSON toolCall 文本协议
[ ] 无 mock fallback
[ ] 新包结构已创建
[ ] 项目仍可编译
[ ] 测试状态清晰，legacy 测试不会误导为真实 Agent 验收
```

---

# 阶段 3：Spring AI ToolCallback 工具系统重构

## 目标

将工具系统从 `Object bean + switch dispatcher` 改造为 `ToolCallback` 注册、解析、白名单、记录体系。

## Prompt

```text
请执行阶段 3：Spring AI ToolCallback 工具系统重构。

目标：
用 Spring AI 原生 ToolCallback 体系替换当前 Object[] tool beans + ToolCallDispatcher switch 的工具执行方式。

请先阅读：
- tool.ToolRegistry
- tool.ToolDescriptor
- tool.ObservationTools
- tool.MarkdownTools
- tool.JsonTools
- tool.CalculatorTools
- tool.TerminateTools
- tool.MockMcpTools
- agent.ToolCallDispatcher
- recorder.ExecutionRecorder
- recorder.ToolCallRecord

新增包/类建议：
- tooling/ToolIdentity.java
- tooling/ToolKeyMapper.java
- tooling/MiniToolCallbackRegistry.java
- tooling/MiniToolCallbackResolver.java
- tooling/RecordingToolCallback.java
- tooling/ToolContextFactory.java
- tooling/ToolExecutionPolicy.java
- tooling/BuiltinToolCallbacks.java

设计要求：
1. ToolIdentity：
   - toolKey，例如 builtin.calculatorTool
   - modelToolName，例如 calculatorTool
   - serviceGroup，例如 builtin
   - toolName，例如 calculatorTool
   - description
   - terminable
   - enabled

2. ToolKeyMapper：
   - toolKey -> modelToolName
   - modelToolName -> toolKey
   - 避免模型工具名包含不适合 function calling 的字符，例如点号。

3. MiniToolCallbackRegistry：
   - 注册所有内置工具为 Spring AI ToolCallback。
   - resolveCallbacks(List<String> allowedToolKeys) 返回 ToolCallback[]。
   - validateAllowedToolKeys。
   - isAllowedByModelToolName。
   - listToolIdentities。

4. RecordingToolCallback：
   - 包装真实 ToolCallback。
   - 调用前记录 ToolCallRecord started 或准备记录。
   - 调用成功记录 resultJson。
   - 调用失败记录 errorMessage。
   - 读取 ToolContext 中的 runId、stepRunId、thinkActRecordId。
   - 不要在具体工具方法里重复记录 ToolCallRecord。

5. ToolContextFactory：
   - 从当前 Run / Step / ModelTurn 创建 ToolContext。
   - 至少包含：
     runId
     rootRunId
     parentRunId
     currentRunId
     runDepth
     stepRunId
     thinkActRecordId
     requestSource
     conversationId
     uploadKey
     serviceGroup
     toolName
     publishedAgentId

6. 保留当前内置工具方法，但工具注册必须通过 ToolCallback。

7. TerminateTools：
   - 只负责返回 finalAnswer 或抛错。
   - 是否终止 workflow 由 Agent/Graph Runtime 根据 tool identity.terminable 和工具结果处理。

8. ToolCallDispatcher：
   - 标记 deprecated。
   - 新主路径不能依赖它。

测试要求：
1. 使用真实 Spring AI ToolCallback 机制构造 calculatorTool ToolCallback，并直接调用 ToolCallback.call，验证结果。
2. 验证 MiniToolCallbackRegistry.resolveCallbacks 只返回白名单工具。
3. 验证未知 toolKey 失败。
4. 验证 RecordingToolCallback 能写 ToolCallRecord。
5. 涉及模型选择工具的测试放到后续阶段。本阶段可直接调用 ToolCallback，不需要模型。
```

## 验收标准

```text
[ ] MiniToolCallbackRegistry 存在
[ ] ToolIdentity / ToolKeyMapper 存在
[ ] 内置工具能以 ToolCallback 形式暴露
[ ] RecordingToolCallback 能记录 ToolCallRecord
[ ] ToolCallDispatcher 不再是新主路径
[ ] 工具白名单仍由后端强校验
[ ] mvn test 通过
```

---

# 阶段 4：User-controlled Tool Calling 真实模型闭环

## 目标

在引入 Graph 之前，先用最小服务证明：DashScope 真实模型 + Spring AI ToolCallingChatOptions + ToolCallingManager + calculatorTool 可以闭环工作，并能记录工具调用。

## Prompt

```text
请执行阶段 4：User-controlled Tool Calling 真实模型闭环。

目标：
实现一个最小真实工具调用服务，证明 Spring AI Tool Calling 主路径可用：
真实 DashScope 模型 -> ChatResponse.hasToolCalls() -> ToolCallingManager.executeToolCalls(...) -> 工具结果回填 -> 模型最终回答。

请新增或实现：
- llm/RealToolCallingService.java
- llm/RealToolCallingRequest.java
- llm/RealToolCallingResult.java
- 可选：dev/RealToolCallingDevController.java

实现要求：
1. 注入 ChatModel，而不是只依赖 ChatClient.content()。
2. 注入 ToolCallingManager。
3. 使用 ToolCallingChatOptions：
   - toolCallbacks 来自 MiniToolCallbackRegistry.resolveCallbacks。
   - internalToolExecutionEnabled(false)。
   - model 可来自 request 或默认 qwen-plus。
   - toolContext 来自 ToolContextFactory。

4. 使用 Spring AI 原生 Message：
   - SystemMessage
   - UserMessage
   - 不再拼接 system/user 为一个 user prompt。

5. 循环逻辑：
   - ChatResponse response = chatModel.call(prompt)
   - 记录 ModelTurnRecord 或临时 ThinkActRecord。
   - while response.hasToolCalls():
     - 调用 ToolCallingManager.executeToolCalls(prompt, response)
     - 记录工具调用结果。
     - prompt = new Prompt(toolExecutionResult.conversationHistory(), chatOptions)
     - response = chatModel.call(prompt)
   - 返回最终文本。

6. 如果 Spring AI Alibaba 当前版本 API 名称与预期不同，请根据 IDE/源码调整，但不得退回 JSON toolCall 文本协议。

7. 新增开发接口：
   POST /api/dev/real-tool-calling/calculate
   请求：
   {
     "expression": "(12 + 8) * 3 / 5"
   }
   Prompt 必须明确要求模型使用 calculatorTool。

测试要求：
1. 需要 AI_DASHSCOPE_API_KEY。
2. 测试真实调用模型。
3. 断言：
   - 最终回答非空。
   - 至少有一次 ToolCallRecord 的 toolKey = builtin.calculatorTool。
   - 工具结果包含 12 或表达式结果。
4. 不允许 FakeLlmClient。
5. 不允许 parse JSON toolCall 文本。

注意：
本阶段是整个重构的关键验证。没有通过真实工具调用闭环，不要进入 Graph 阶段。
```

## 验收标准

```text
[ ] RealToolCallingService 使用 ChatModel + ToolCallingChatOptions
[ ] internalToolExecutionEnabled(false)
[ ] 使用 ToolCallingManager.executeToolCalls
[ ] 使用 Spring AI Message / Prompt
[ ] 真实 DashScope 调用 calculatorTool 成功
[ ] ToolCallRecord 落库
[ ] 无 JSON toolCall 协议
```

---

# 阶段 5：Graph State 与执行记录模型升级

## 目标

为 Spring AI Alibaba Graph Runtime 准备统一状态模型和更真实的执行记录：Graph State、GraphEventRecord、ModelTurnRecord、增强 AgentRun / StepRunRecord / ToolCallRecord。

## Prompt

```text
请执行阶段 5：Graph State 与执行记录模型升级。

目标：
在引入 Template -> Graph 编译器之前，先升级运行状态和执行记录表，使它们能承载真实 Graph / Agent Runtime。

请先阅读：
- runtime.MiniExecutionContext
- runtime.ExecutionContextFactory
- recorder.AgentRun
- recorder.StepRunRecord
- recorder.ThinkActRecord
- recorder.ToolCallRecord
- recorder.ExecutionRecorder
- recorder.RunDetailQueryService
- executor.SyncRunExecutor

修改要求：
1. 新增 graph/GraphStateKeys.java：
   包含 runId/rootRunId/parentRunId/currentRunId/runDepth/templateId/templateName/publishedAgentId/serviceGroup/toolName/userInput/inputParams/requestSource/conversationId/uploadKey/stepResults/messages/finalResult/finished/error 等 key。

2. 新增 runtime/InvocationSnapshot.java：
   保存一次执行的完整请求快照：
   - runId
   - rootRunId
   - parentRunId
   - currentRunId
   - runDepth
   - requestSource
   - conversationId
   - uploadKey
   - userInput
   - inputParams
   - templateId
   - templateName
   - publishedAgentId
   - serviceGroup
   - toolName
   - toolCallId

3. AgentRun 增加字段：
   - requestSource
   - conversationId
   - uploadKey
   - toolCallId
   - invocationSnapshotJson
   - graphId
   - graphVersion
   - modelProvider
   - modelName
   - totalModelCalls
   - totalToolCalls

4. StepRunRecord 增加字段：
   - graphNodeId
   - agentType
   - allowedToolsJson
   - requiredToolsJson
   - durationMs

5. 新增 ModelTurnRecord，替代或并行 ThinkActRecord：
   - id
   - runId
   - stepRunId
   - graphNodeId
   - roundIndex
   - modelName
   - requestMessagesJson
   - responseMessageJson
   - hasToolCalls
   - finishReason
   - tokenUsageJson
   - status
   - startedAt
   - finishedAt
   - durationMs

6. 新增 GraphEventRecord：
   - id
   - runId
   - graphId
   - graphNodeId
   - eventType
   - stateBeforeJson
   - stateDeltaJson
   - stateAfterJson
   - checkpointId
   - errorMessage
   - createdAt

7. ToolCallRecord 增强字段：
   - modelToolName
   - toolInputJson
   - toolOutputJson
   - toolContextJson
   - durationMs
   - status

8. ExecutionRecorder 增加方法：
   - createPendingRun(InvocationSnapshot,...)
   - startGraphEvent / finishGraphEvent / failGraphEvent
   - startModelTurn / finishModelTurn / failModelTurn
   - startToolCall / finishToolCall / failToolCall
   - incrementModelCallCount / incrementToolCallCount

9. 修复上下文丢失：
   - SyncRunExecutor.toContext 不得硬编码 RequestSource.INTERNAL_TOOL。
   - 必须从 AgentRun.invocationSnapshotJson 恢复完整上下文。

10. RunDetailQueryService：
   - 新增或扩展返回结构，包含 graphEvents、modelTurns、toolCalls。
   - 兼容旧字段可以保留，但新详情应以 ModelTurnRecord 为主。

测试要求：
1. 创建 AgentRun 时 invocationSnapshotJson 完整保存。
2. 从 AgentRun 恢复上下文时 requestSource/conversationId/uploadKey 不丢失。
3. 可以创建 GraphEventRecord、ModelTurnRecord、ToolCallRecord 并查询详情树。
4. 不涉及模型的测试可以是普通 JPA/Service 测试，但不允许 mock Agent/LLM 行为。
```

## 验收标准

```text
[ ] InvocationSnapshot 存在
[ ] GraphStateKeys 存在
[ ] AgentRun 保存完整请求快照
[ ] requestSource/conversationId/uploadKey 不再丢失
[ ] ModelTurnRecord 存在
[ ] GraphEventRecord 存在
[ ] Run detail 可返回新结构
[ ] mvn test 通过
```

---

# 阶段 6：Template -> Graph 编译器

## 目标

把 `FuncAgentTemplate` 编译成 Spring AI Alibaba Graph 的顺序工作流。每个 `FuncAgentStep` 对应一个 Graph Node。

## Prompt

```text
请执行阶段 6：Template -> Graph 编译器。

目标：
实现 FuncAgentTemplate 到 Spring AI Alibaba Graph 的编译器。第一版只支持顺序步骤：START -> step_1 -> step_2 -> ... -> END。

请先阅读：
- template.FuncAgentTemplate
- template.FuncAgentStep
- graph 包当前代码
- Spring AI Alibaba Graph 相关依赖实际 API

新增类建议：
- graph/MiniLynxeGraphCompiler.java
- graph/TemplateGraphDefinition.java
- graph/CompiledTemplateGraph.java
- graph/StepNodeFactory.java
- graph/GraphStateFactory.java
- graph/GraphRuntimeAdapter.java

实现要求：
1. MiniLynxeGraphCompiler.compile(FuncAgentTemplate template)：
   - 读取 steps，按 stepOrder 排序。
   - 为每个 step 创建 graph node。
   - 顺序连接 edges。
   - 创建 end/final node。

2. GraphStateFactory：
   - 根据 InvocationSnapshot 创建初始 Graph state。
   - state 中必须包含 GraphStateKeys 里的核心字段。

3. StepNodeFactory：
   - 本阶段可以先创建占位 node，返回“step node invoked”并写 GraphEventRecord。
   - 不要在本阶段直接接真实 Agent。
   - 目的是先验证 Graph 编译和运行链路。

4. GraphRuntimeAdapter：
   - 包装 Spring AI Alibaba Graph 的实际 compile/invoke API。
   - 如果 API 与预期不同，请根据依赖源码调整。
   - 不得退回旧 AgentOrchestrator。

5. GraphEventRecord：
   - 每个 node 执行开始/结束写事件。

6. Executor 暂时不要完全迁移到 Graph。可以提供 dev/test service 来运行已编译 graph。

测试要求：
1. 创建三步骤模板。
2. 编译为 Graph。
3. 运行 Graph。
4. 验证三个 step node 都执行。
5. 验证 GraphEventRecord 记录节点顺序。
6. 不调用大模型也可以，因为本阶段只测试 Graph 编译和节点运行；但不要使用 FakeLlmClient。
```

## 验收标准

```text
[ ] MiniLynxeGraphCompiler 存在
[ ] FuncAgentTemplate 可编译为顺序 Graph
[ ] Graph State 初始化正确
[ ] Graph node 执行事件可记录
[ ] 不依赖旧 AgentOrchestrator 主路径
[ ] mvn test 通过
```

---

# 阶段 7：StepAgentFactory 与 Agent Framework 接入

## 目标

每个 `FuncAgentStep` 不再由旧 `MiniDynamicAgent` 执行，而是由 Spring AI Alibaba Agent Framework 的 Step Agent / React Agent / 可用 Agent 类型执行。

## Prompt

```text
请执行阶段 7：StepAgentFactory 与 Agent Framework 接入。

目标：
将 FuncAgentStep 映射为 Spring AI Alibaba Agent Framework 中的可执行 Agent，并接入 Graph node。

请先阅读：
- graph/MiniLynxeGraphCompiler
- graph/StepNodeFactory
- tooling/MiniToolCallbackRegistry
- llm/RealToolCallingService
- template.FuncAgentStep
- Spring AI Alibaba Agent Framework 实际 API

新增类建议：
- agentframework/StepAgentFactory.java
- agentframework/MiniLynxeAgentFactory.java
- agentframework/AgentInstructionBuilder.java
- agentframework/AgentInvocationResult.java
- agentframework/AgentRuntimeProperties.java

实现要求：
1. StepAgentFactory.createStepAgent(FuncAgentStep step, InvocationSnapshot snapshot)：
   - 使用 step.agentName 作为 Agent 名称。
   - 使用 step.instruction / expectedOutput 生成系统指令。
   - 使用 step.modelName 或默认模型 qwen-plus。
   - 使用 MiniToolCallbackRegistry.resolveCallbacks(step.allowedToolKeys)。
   - 设置 maxIterations / maxRounds。

2. AgentInstructionBuilder：
   - 生成真实 Agent 指令。
   - 不包含 JSON toolCall 示例。
   - 明确要求：需要工具时必须调用工具，不得假装调用。
   - 明确要求：不要输出隐藏推理链。

3. StepNodeFactory：
   - 从占位 node 改为真实调用 StepAgent。
   - 每个节点执行时：
     - startStep
     - startModelTurn / finishModelTurn
     - 通过 ToolCallback 记录 ToolCall
     - finishStep 或 failStep
     - 更新 Graph state 的 stepResults

4. 如果 Agent Framework 当前 API 不能直接暴露每轮模型调用事件：
   - 先用 Graph node 内部调用 RealToolCallingService 作为 StepAgent 的执行实现。
   - 但必须保留 Agent Framework 接入点和文档说明。
   - 不得回退到 JSON toolCall。

5. terminateTool 行为：
   - 如果本 step 调用了 terminable 工具，Graph state.finished=true。
   - Graph 后续节点应跳过或通过条件边直接结束。

测试要求：
1. 使用真实 API Key。
2. 创建一个一节点计算模板：允许 calculatorTool，且要求必须使用 calculatorTool。
3. 编译为 Graph 并执行。
4. 验证 ToolCallRecord 包含 builtin.calculatorTool。
5. 验证 StepRunRecord COMPLETED。
6. 验证 finalResult 非空。
```

## 验收标准

```text
[ ] StepAgentFactory 存在
[ ] FuncAgentStep 可映射为真实 Agent/Step 执行单元
[ ] Graph node 可调用真实模型
[ ] Graph node 可调用真实 ToolCallback
[ ] calculatorTool 真实调用成功
[ ] 记录 Step/ModelTurn/ToolCall
[ ] 无 JSON toolCall 协议
```

---

# 阶段 8：执行入口迁移到 GraphRunExecutor

## 目标

让现有同步/异步执行入口不再走旧 `SyncRunExecutor -> AgentOrchestrator -> MiniDynamicAgent`，而是走新 `GraphRunExecutor`。

## Prompt

```text
请执行阶段 8：执行入口迁移到 GraphRunExecutor。

目标：
将 /api/executor/executeByToolNameSync 和 /api/executor/executeByToolNameAsync 的主执行路径迁移到 Graph Runtime。

请先阅读：
- ExecutorFacadeService
- SyncRunExecutor
- AsyncRunExecutor
- AgentOrchestrator
- Graph compiler/runtime 相关新类
- ExecutionRecorder

新增/修改类建议：
- executor/GraphRunExecutor.java
- executor/GraphAsyncRunExecutor.java
- executor/RunSubmissionService.java
- executor/RunRecoveryService.java

修改要求：
1. RunSubmissionService：
   - 根据 ExecuteToolRequest 查 PublishedFuncAgent。
   - 查 FuncAgentTemplate。
   - 创建 InvocationSnapshot。
   - 创建 AgentRun PENDING。
   - 不丢失 requestSource/conversationId/uploadKey/inputParams。

2. GraphRunExecutor.execute(runId)：
   - 从 AgentRun.invocationSnapshotJson 恢复 InvocationSnapshot。
   - 查 template。
   - compile template -> graph。
   - 初始化 graph state。
   - markRunRunning。
   - 执行 Graph。
   - 根据 graph state finalResult/finished/error 完成或失败 run。

3. GraphAsyncRunExecutor：
   - 用 @Async("miniLynxeExecutor") 执行 GraphRunExecutor。
   - 异步异常必须 failRun，不得吞掉。

4. ExecutorFacadeService：
   - executeByToolNameSync 调 GraphRunExecutor。
   - executeByToolNameAsync 调 GraphAsyncRunExecutor。
   - 不再调用旧 SyncRunExecutor / AsyncRunExecutor 主路径。

5. 旧 SyncRunExecutor / AsyncRunExecutor / AgentOrchestrator：
   - 标记 deprecated 或删除。
   - 如果删除影响较大，可保留但不再注入主执行入口。

测试要求：
1. 使用真实 API Key。
2. 创建并发布计算模板。
3. 调用 executeByToolNameSync。
4. 验证 Run COMPLETED。
5. 验证 ToolCallRecord 包含 calculatorTool。
6. 调用 executeByToolNameAsync，轮询 details，最终 COMPLETED。
7. 禁用 PublishedFuncAgent 后执行应失败或 404。
```

## 验收标准

```text
[ ] 同步执行入口走 GraphRunExecutor
[ ] 异步执行入口走 GraphAsyncRunExecutor
[ ] 旧 AgentOrchestrator 不再是主路径
[ ] requestSource/conversationId/uploadKey 不丢失
[ ] 真实同步执行通过
[ ] 真实异步执行通过
```

---

# 阶段 9：terminateTool 与条件结束

## 目标

让 `terminateTool` 通过真实 ToolCallback 调用后能够结束 Graph 工作流，跳过后续步骤，并正确写 finalResult。

## Prompt

```text
请执行阶段 9：terminateTool 与条件结束。

目标：
当真实模型调用 builtin.terminateTool 时，Graph Runtime 必须停止后续步骤，并将 finalAnswer 写入 AgentRun.finalResult。

请先阅读：
- TerminateTools
- ToolIdentity / RecordingToolCallback
- GraphStateKeys
- StepNodeFactory
- GraphRunExecutor
- ExecutionRecorder

修改要求：
1. terminateTool 仍然是 ToolCallback。
2. RecordingToolCallback 检测 ToolIdentity.terminable=true。
3. 当 terminable 工具成功返回：
   - 在 ToolCallRecord 中 terminable=true。
   - 将 finalAnswer 写入当前 Graph state。
   - 将 finished=true 写入当前 Graph state。
   - 当前 Step 完成。
   - Graph 后续节点跳过或通过条件边进入 END。

4. 如果 finalAnswer 为空：
   - 工具调用失败。
   - 当前 Step 失败。
   - Run FAILED。

5. Graph 编译器：
   - 支持每个 step 后检查 finished 状态。
   - 如果 finished=true，跳到 END。

测试要求：
1. 使用真实 API Key。
2. 创建两步骤模板：
   - step1 允许 terminateTool，并明确要求直接调用 terminateTool 返回 finalAnswer: "early-final-answer"。
   - step2 是不应执行的步骤。
3. 同步执行。
4. 验证：
   - Run COMPLETED。
   - finalResult 包含 early-final-answer。
   - ToolCallRecord 有 builtin.terminateTool 且 terminable=true。
   - StepRunRecord 只有 step1，或 step2 被标记 SKIPPED。
5. 测试 finalAnswer 为空时失败。
```

## 验收标准

```text
[ ] terminateTool 真实 ToolCallback 调用成功
[ ] terminable=true 被记录
[ ] Graph 可提前结束
[ ] 后续步骤不执行或标记 SKIPPED
[ ] finalResult 正确写入
[ ] 空 finalAnswer 会失败
```

---

# 阶段 10：PublishedFuncAgent 作为工具调用

## 目标

实现真正的 Func-Agent 可组合性：一个 Agent 可以通过工具调用另一个已发布的 Func-Agent。

## Prompt

```text
请执行阶段 10：PublishedFuncAgent 作为工具调用。

目标：
实现 funcAgent.callTool，使已发布的 Func-Agent 可以作为工具被其他 Agent 调用。这是 miniLynxe 从工作流 Demo 变成可扩展 Agent 系统的关键。

请新增：
- tooling/FuncAgentToolCallback.java
- tooling/FuncAgentToolInput.java
- tooling/FuncAgentToolResult.java
- runtime/RunDepthPolicy.java
- executor/ChildRunSubmissionService.java

工具定义：
toolKey: builtin.callFuncAgentTool
modelToolName: callFuncAgentTool
参数：
{
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "input": "...",
  "inputParams": {}
}

实现要求：
1. FuncAgentToolCallback 从 ToolContext 还原父级上下文。
2. 根据 serviceGroup + toolName 查 PublishedFuncAgent。
3. 查对应 FuncAgentTemplate。
4. 调用 ExecutionContextFactory.createChildContext 或新的 InvocationSnapshotFactory 创建 child invocation。
5. child context 必须：
   - rootRunId = parent.rootRunId
   - parentRunId = parent.currentRunId
   - currentRunId = child runId
   - runDepth = parent.runDepth + 1
   - toolCallId = 当前 ToolCallRecord id 或 tool call id
   - requestSource = INTERNAL_TOOL
6. 创建 child AgentRun。
7. 调用 GraphRunExecutor 同步执行 child run。
8. 将 child finalResult 作为工具结果返回给父 Agent。
9. RunDepthPolicy：
   - maxRunDepth 默认 3。
   - 超过深度拒绝执行。
   - 防止同一个 serviceGroup.toolName 直接递归调用自己。

10. 执行详情：
   - 父 ToolCallRecord 应记录 childRunId。
   - RunDetailQueryService 能显示 childRuns 或提供链接。

测试要求：
1. 使用真实 API Key。
2. 创建并发布一个子 Func-Agent，例如 math.calcAnalysis。
3. 创建父 Func-Agent，某一步允许 builtin.callFuncAgentTool，并要求调用 math.calcAnalysis。
4. 执行父 Func-Agent。
5. 验证：
   - 父 Run COMPLETED。
   - 子 Run COMPLETED。
   - 子 Run.rootRunId = 父 Run.rootRunId。
   - 子 Run.parentRunId = 父 Run.currentRunId。
   - 父 ToolCallRecord 记录 callFuncAgentTool。
   - 工具结果包含子 Run finalResult。
```

## 验收标准

```text
[ ] builtin.callFuncAgentTool 存在
[ ] PublishedFuncAgent 可作为 ToolCallback 被调用
[ ] child AgentRun 正确创建
[ ] rootRunId/parentRunId/currentRunId/runDepth 正确
[ ] 防递归/深度限制存在
[ ] 父子执行详情可追踪
```

---

# 阶段 11：工具策略、requiredToolKeys 与真实测试稳定性

## 目标

真实大模型测试具有不确定性。为了让测试稳定且系统更可靠，需要为 Step 增加工具策略：允许工具、必用工具、禁止工具、终止必需等。

## Prompt

```text
请执行阶段 11：工具策略、requiredToolKeys 与真实测试稳定性。

目标：
增强 FuncAgentStep 的工具约束能力，使真实模型测试不再依赖模型是否“自觉”调用工具。

请修改：
- FuncAgentStep
- StepRequest / StepResponse
- TemplateService 校验
- SampleDataInitializer
- StepAgentFactory / StepNodeFactory

新增枚举：
- ToolChoicePolicy
  - AUTO
  - REQUIRED_ANY
  - REQUIRED_ALL
  - FORBIDDEN
  - TERMINATE_REQUIRED

新增字段：
FuncAgentStep：
- requiredToolKeys
- toolChoicePolicy
- outputContractJson，可选

行为要求：
1. allowedToolKeys：仍然表示允许使用哪些工具。
2. requiredToolKeys：表示本步骤必须调用哪些工具。
3. toolChoicePolicy：
   - AUTO：模型自行决定。
   - REQUIRED_ANY：requiredToolKeys 至少调用一个。
   - REQUIRED_ALL：requiredToolKeys 全部调用。
   - FORBIDDEN：不得调用任何工具。
   - TERMINATE_REQUIRED：必须调用 terminable 工具。

4. Step 执行结束后检查实际 ToolCallRecord：
   - 如果 required tools 未满足，Step FAILED。
   - 如果 FORBIDDEN 但调用了工具，Step FAILED。
   - 如果 TERMINATE_REQUIRED 但没有 terminateTool，Step FAILED。

5. AgentInstructionBuilder：
   - 根据 policy 加入清晰系统指令。
   - 不使用 JSON toolCall。

测试要求：
1. 使用真实 API Key。
2. 计算步骤设置 REQUIRED_ALL + requiredToolKeys=[builtin.calculatorTool]。
3. 执行后必须存在 calculatorTool ToolCallRecord。
4. 如果模型未调用 required tool，测试应失败并暴露问题，而不是默默通过。
5. FORBIDDEN 策略测试：要求模型直接回答，不允许工具调用。
```

## 验收标准

```text
[ ] FuncAgentStep 支持 requiredToolKeys/toolChoicePolicy
[ ] API DTO 支持新字段
[ ] Template 校验新字段
[ ] Step 后置校验工具策略
[ ] 真实测试稳定性提升
[ ] 示例模板更新
```

---

# 阶段 12：页面与执行详情升级

## 目标

让页面能观察真实 Graph / Agent / Tool Calling 执行过程，而不是只看旧 ThinkAct 结构。

## Prompt

```text
请执行阶段 12：页面与执行详情升级。

目标：
更新 API 和 Thymeleaf 页面，使用户能查看真实 Graph Runtime 执行详情。

请先阅读：
- RunDetailQueryService
- recorder dto
- web/PageController
- resources/templates/run-detail.html
- static/app.js
- static/app.css

修改要求：
1. GET /api/executor/details/{runId} 返回增强结构：
   - run 基本信息
   - invocationSnapshot
   - graphEvents
   - steps
   - modelTurns
   - toolCalls
   - childRuns
   - finalResult
   - errorMessage

2. 页面 /runs/{runId} 展示：
   - Run Overview
   - Graph Overview
   - Invocation Snapshot
   - Step / Node timeline
   - Model Turn timeline
   - Tool Call table
   - Child Runs
   - Final Result

3. ToolCall 展示：
   - toolKey
   - modelToolName
   - input
   - output
   - status
   - duration
   - error
   - childRunId 如果存在

4. 如果 Run 仍 RUNNING，页面可手动刷新或简单轮询。

5. 创建模板页面：
   - JSON 示例加入 requiredToolKeys/toolChoicePolicy。

6. 发布工具和执行工具页面保留。

测试要求：
1. MockMvc 或真实启动测试页面 200。
2. 执行一个真实计算 Agent 后，详情 API 包含 ToolCallRecord。
3. 页面能渲染详情，不报 JS 错误。
```

## 验收标准

```text
[ ] 详情 API 返回 Graph/ModelTurn/ToolCall
[ ] 页面展示真实工具调用
[ ] 页面展示 childRuns
[ ] 模板示例包含 toolChoicePolicy
[ ] mvn test 通过
```

---

# 阶段 13：示例模板重写为真实 Agent 示例

## 目标

重写示例数据，让它们真正使用真实模型和真实工具，而不是依赖 mock fallback 或 JSON 协议。

## Prompt

```text
请执行阶段 13：示例模板重写为真实 Agent 示例。

目标：
更新 SampleDataInitializer，提供能够用真实 DashScope + ToolCallback 跑通的示例模板。

请更新示例：

示例 1：计算分析助手
发布工具：math.calcAnalysis
步骤：
1. 问题理解 Agent
   - allowedToolKeys: [] 或 builtin.observationTool
   - toolChoicePolicy: AUTO 或 FORBIDDEN
2. 计算 Agent
   - allowedToolKeys: [builtin.calculatorTool]
   - requiredToolKeys: [builtin.calculatorTool]
   - toolChoicePolicy: REQUIRED_ALL
3. 答案生成 Agent
   - allowedToolKeys: [builtin.terminateTool]
   - requiredToolKeys: [builtin.terminateTool]
   - toolChoicePolicy: TERMINATE_REQUIRED

示例 2：文章总结助手
发布工具：writing.articleSummary
步骤：
1. 主题识别 Agent
2. 观点提取 Agent
3. 报告生成 Agent + terminateTool

示例 3：父子 Agent 调用示例
发布工具：demo.parentCalcReporter
步骤：
1. 调用 math.calcAnalysis 子 Agent
   - allowedToolKeys: [builtin.callFuncAgentTool]
   - requiredToolKeys: [builtin.callFuncAgentTool]
   - toolChoicePolicy: REQUIRED_ALL
2. 整合结果并 terminate

要求：
1. 初始化幂等。
2. 不再依赖 mock fallback。
3. 示例 prompt 明确要求使用工具，但不出现 JSON toolCall。
4. README 和 API_EXAMPLES 更新真实调用示例。

测试要求：
1. 使用真实 API Key。
2. 初始化示例数据。
3. 执行 math.calcAnalysis，验证 calculatorTool 被调用。
4. 执行 demo.parentCalcReporter，验证 callFuncAgentTool 被调用，并产生 child run。
```

## 验收标准

```text
[ ] 示例数据真实可执行
[ ] math.calcAnalysis 必须调用 calculatorTool
[ ] parentCalcReporter 必须调用 callFuncAgentTool
[ ] README/API_EXAMPLES 更新
[ ] 示例初始化幂等
```

---

# 阶段 14：全真实 API Key 集成测试体系

## 目标

删除 FakeLlmClient / mock Agent 测试，建立真实 API Key 的集成测试体系。

## Prompt

```text
请执行阶段 14：全真实 API Key 集成测试体系。

目标：
项目测试策略改为：所有 Agent / LLM / Tool Calling / Graph 执行相关测试都使用真实 AI_DASHSCOPE_API_KEY。删除或迁移 FakeLlmClient 测试。

请先阅读 src/test/java 全部测试。

修改要求：
1. 删除或禁用 FakeLlmClient。
2. 删除 MiniDynamicAgentTests 或改为 legacy 删除计划，不再作为主验收。
3. 新增测试基类：RealAgentIntegrationTestBase。
   - @BeforeAll 检查 AI_DASHSCOPE_API_KEY。
   - 如果没有 API Key，测试失败并说明原因。
   - 不使用 Assumptions 跳过。

4. 新增测试：
   - RealDashScopeSmokeIT：真实模型返回非空文本。
   - RealToolCallingIT：真实调用 calculatorTool。
   - RealGraphWorkflowIT：模板编译 Graph 并执行。
   - RealExecutorSyncIT：通过 /api/executor/executeByToolNameSync 执行。
   - RealExecutorAsyncIT：异步执行并轮询到完成。
   - RealTerminateIT：terminateTool 提前结束。
   - RealFuncAgentToolIT：父 Agent 调子 Agent。
   - ToolPolicyIT：requiredToolKeys / toolChoicePolicy 生效。

5. 测试断言原则：
   - 不断言大模型自然语言全文。
   - 断言状态、工具调用记录、finalResult 非空、run 关系、policy 结果。

6. Maven：
   - 如果当前 mvn test 会运行所有真实测试，则 README 必须说明会消耗真实模型 API。
   - 可以增加 profile real-agent-tests，但用户要求全真实，因此默认测试也应要求 API key。

7. CI 文档：
   - 说明 GitHub Actions 需要配置 AI_DASHSCOPE_API_KEY secret。

运行：
- mvn test
或
- mvn verify

必须在真实 API Key 环境通过。
```

## 验收标准

```text
[ ] FakeLlmClient 不再用于主测试
[ ] Agent/LLM/Tool/Graph 测试全部真实 API Key
[ ] 缺 API Key 测试失败而不是跳过
[ ] 真实 calculatorTool 测试通过
[ ] 真实 Graph workflow 测试通过
[ ] 真实父子 Func-Agent 测试通过
```

---

# 阶段 15：删除旧内核与清理架构

## 目标

在新 Graph Runtime 主路径稳定后，删除旧内核，避免双路径混乱。

## Prompt

```text
请执行阶段 15：删除旧内核与清理架构。

目标：
新 Graph Runtime 已成为主路径后，删除旧 MiniDynamicAgent / MiniAgentLoop / JSON toolCall 相关类和测试，清理文档，避免学习者混淆。

请删除或彻底废弃：
- agent/MiniDynamicAgent.java
- agent/MiniAgentLoop.java
- agent/MiniAgentMessageBuilder.java
- agent/MiniAgentMessage.java
- agent/LlmClientPort.java
- agent/LlmClientResponse.java
- agent/ToolCallRequest.java
- agent/ToolDispatchResult.java
- agent/RealSpringAiLlmClient.java
- agent/ToolCallDispatcher.java
- orchestration/AgentOrchestrator.java 如果已无主路径使用
- orchestration/MiniDynamicAgentFactory.java
- 相关 FakeLlmClient 测试
- 文档中 JSON toolCall 协议描述

要求：
1. 删除前用搜索确认没有主代码引用。
2. 如果有类名仍被页面或测试引用，迁移到新 Graph Runtime。
3. README / DESIGN / LEARNING_GUIDE 全部更新为新架构。
4. API_EXAMPLES 更新为真实 API Key 调用。
5. 保留迁移说明：旧版本为何删除 mock/JSON 协议。

运行：
- mvn test

必须通过。
```

## 验收标准

```text
[ ] 旧 MiniDynamicAgent 内核删除或不再存在
[ ] JSON toolCall 协议文档删除
[ ] 主执行路径唯一：GraphRunExecutor
[ ] 测试全部通过
[ ] 文档与代码一致
```

---

# 阶段 16：生产化学习边界与安全策略

## 目标

项目不是生产平台，但要具备可用 Agent 系统的基本安全和稳定边界。

## Prompt

```text
请执行阶段 16：生产化学习边界与安全策略。

目标：
为真实 Agent 系统加入必要边界，避免工具调用失控、子 Agent 递归、费用不可控、上下文无限增长。

请实现或检查：
1. ExecutionBudget：
   - maxTotalModelCalls
   - maxTotalToolCalls
   - maxRunDepth
   - maxStepCount
   - maxTokensPerRun，可选

2. RunDepthPolicy：
   - 防止无限子 Agent 调用。
   - 防止同一个 agent 直接递归调用自己。

3. ToolExecutionPolicy：
   - 只允许白名单工具。
   - requiredToolKeys 必须满足。
   - 禁止危险工具。

4. ModelCallPolicy：
   - 每个 step 可设置 modelName。
   - 如果 modelName 为空，用默认模型。
   - 如果 modelName 不在允许列表，拒绝执行。

5. Prompt 安全：
   - 用户输入不得拼进 system rules。
   - SystemMessage 和 UserMessage 分离。
   - 不要求模型输出隐藏推理链。

6. 费用提示：
   - README 明确真实 API Key 测试会消耗模型调用额度。

7. 错误处理：
   - 工具失败应写 ToolCallRecord.errorMessage。
   - Step 失败应写 StepRunRecord.errorMessage。
   - Run 失败应写 AgentRun.errorMessage。
   - API 不返回堆栈。

测试要求：
1. 超过 maxRunDepth 拒绝。
2. 超过 maxTotalToolCalls 拒绝。
3. 不允许模型名拒绝。
4. 未授权工具拒绝。
```

## 验收标准

```text
[ ] ExecutionBudget 生效
[ ] RunDepthPolicy 生效
[ ] ToolExecutionPolicy 生效
[ ] ModelCallPolicy 生效
[ ] 错误记录完整
[ ] README 有真实 API 调用费用提示
```

---

# 阶段 17：最终文档与验收脚本

## 目标

输出最终可学习文档、可复制 API 示例、端到端验收脚本。

## Prompt

```text
请执行阶段 17：最终文档与验收脚本。

目标：
在重构完成后，更新所有文档，使项目成为一个可学习、可运行、可验证的真实 Java Agent 系统。

请更新：
1. README.md
   - 项目定位：基于 Spring AI Alibaba Agent Framework / Graph 的真实 Agent 系统。
   - 必须配置 AI_DASHSCOPE_API_KEY。
   - 如何启动。
   - 如何运行真实测试。
   - 真实 API 调用会产生费用。

2. DESIGN.md
   - 新架构图。
   - Template -> Graph 编译。
   - StepAgent / Agent Framework。
   - ToolCallback 工具系统。
   - Graph State。
   - Execution Recorder。
   - FuncAgent 作为工具调用。

3. LEARNING_GUIDE.md
   - 推荐学习顺序：
     1. Template / Publish
     2. ToolCallback
     3. Graph State
     4. StepAgent
     5. GraphRunExecutor
     6. FuncAgentToolCallback
     7. Execution Records

4. API_EXAMPLES.md
   - 创建模板。
   - 发布工具。
   - 同步执行。
   - 异步执行。
   - 查询详情。
   - 执行 math.calcAnalysis。
   - 执行 demo.parentCalcReporter。

5. 新增 scripts 或 docs：
   - scripts/e2e_real_agent_smoke.sh 或 PowerShell 版本。
   - docs/REAL_AGENT_ACCEPTANCE.md。

最终验收脚本必须覆盖：
1. 检查 AI_DASHSCOPE_API_KEY。
2. 启动应用。
3. 初始化示例数据。
4. 执行 math.calcAnalysis。
5. 查询详情，确认 calculatorTool 调用。
6. 执行 demo.parentCalcReporter。
7. 查询详情，确认 child run。

运行：
- mvn test
- 手动或脚本执行端到端验收

完成后输出最终总结：
1. 当前项目能力清单。
2. 与旧 mock 版本相比的变化。
3. 尚未实现的生产能力。
4. 下一步建议。
```

## 验收标准

```text
[ ] README/DESIGN/LEARNING_GUIDE/API_EXAMPLES 全部更新
[ ] 有真实端到端验收脚本
[ ] 文档不再描述 mock fallback 为主能力
[ ] 文档不再描述 JSON toolCall 协议为主路径
[ ] mvn test 通过
[ ] 端到端真实 API Key 验收通过
```

---

# 最终总验收标准

整个重构完成后，项目必须满足：

```text
[ ] 无 API_DASHSCOPE_API_KEY 时应用或 Agent 测试 fail fast
[ ] 不存在 FakeLlmClient 主测试
[ ] 不存在 JSON toolCall 主执行协议
[ ] 主执行入口使用 GraphRunExecutor
[ ] FuncAgentTemplate 可编译为 Graph
[ ] FuncAgentStep 可作为真实 StepAgent 执行
[ ] 工具系统使用 Spring AI ToolCallback
[ ] 工具调用使用真实 DashScope + Spring AI Tool Calling
[ ] ToolCallRecord 能记录真实工具调用
[ ] terminateTool 可结束 Graph workflow
[ ] PublishedFuncAgent 可作为工具被其他 Agent 调用
[ ] 父子 run 可追踪 rootRunId/parentRunId/currentRunId/runDepth
[ ] requiredToolKeys / toolChoicePolicy 生效
[ ] 同步执行可用
[ ] 异步执行可用
[ ] 执行详情页面可观察 Graph/Step/ModelTurn/ToolCall/ChildRun
[ ] README/DESIGN/API_EXAMPLES 与真实代码一致
[ ] mvn test 或 mvn verify 在真实 API Key 环境通过
```

---

# Codex 注意事项

给 Codex 的额外约束：

```text
1. 遇到 Spring AI Alibaba API 不确定时，先阅读本地依赖源码或官方文档，不要猜 API。
2. 不要为了让测试通过而恢复 mock/fake/stub。
3. 不要把 JSON toolCall 文本协议重新引入主路径。
4. 不要一次性重写所有文件。每阶段小步提交。
5. 不要删除模板/发布/记录/页面这些已有价值模块，除非已有新实现替代。
6. 不要引入危险工具，例如 shell、任意 HTTP、任意文件删除、数据库写入工具。
7. 用户输入必须放入 UserMessage，不要拼进 SystemMessage 的规则区域。
8. 不记录隐藏推理链，只记录可展示模型输出、工具调用、工具结果和状态事件。
9. 所有真实大模型测试应断言行为结构，不断言自然语言全文。
10. 每次完成后必须说明是否仍有旧路径残留。
```
