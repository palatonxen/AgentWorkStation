# Codex 实现 Mini-Lynxe Workstation v2 的完整 Prompt 文档

> 用途：本文件是一份可以直接投喂给 Codex 的开发提示词手册。  
> 项目目标：从零实现一个 **Spring Boot + Spring AI + Spring AI Alibaba** 的轻量级 Func-Agent / 多 Agent 工作站学习项目。  
> 项目名称：`mini-lynxe-workstation-v2`  
> 推荐使用方式：不要一次性让 Codex 完成所有代码。先把“全局主控 Prompt”发给 Codex，然后按阶段逐步执行“阶段 Prompt”。每个阶段完成后，让 Codex 自检、运行测试、提交说明，再进入下一阶段。

---

## 0. 给 Codex 的使用原则

### 0.1 推荐工作方式

你可以这样使用 Codex：

1. 创建一个空 Git 仓库。
2. 将本文档放入仓库根目录，例如 `CODEX_IMPLEMENTATION_PROMPTS.md`。
3. 第一次任务，把“全局主控 Prompt”复制给 Codex，让它阅读并建立项目约束。
4. 后续每次只复制一个阶段的 Prompt 给 Codex。
5. 每个阶段要求 Codex：
   - 先阅读已有代码。
   - 再给出实现计划。
   - 再修改代码。
   - 再运行测试。
   - 最后总结改动、风险和下一步。
6. 只在当前阶段完成并通过测试后，再进入下一阶段。

### 0.2 推荐 Codex 执行模式

如果使用 Codex 的 Ask / Code 模式：

- **Ask 模式**：用于让 Codex 分析架构、检查代码、解释问题，不直接修改代码。
- **Code 模式**：用于让 Codex 实际创建文件、修改代码、运行测试、准备提交。

本项目大多数阶段应使用 Code 模式，但在进入新阶段前，可以先用 Ask 模式让 Codex 阅读项目并确认当前状态。

### 0.3 每次给 Codex 的通用收尾要求

每个阶段 Prompt 末尾都建议加上：

```text
完成后请：
1. 列出你创建或修改的文件。
2. 说明关键设计选择。
3. 运行可用测试或至少运行 mvn test / mvn -q test。
4. 如果测试无法运行，请说明原因和你已经做过的验证。
5. 给出下一阶段建议。
```

---

# 1. 全局主控 Prompt

下面这段 Prompt 建议作为第一次任务直接发给 Codex。

```text
你是本仓库的主力开发 Agent。请帮助我从零实现一个学习项目：mini-lynxe-workstation-v2。

项目目标：
实现一个基于 Spring Boot + Spring AI + Spring AI Alibaba DashScope 的轻量级 Func-Agent / 多 Agent 工作站学习项目。它不是生产级 Lynxe 复刻，而是一个足够小、可运行、可学习的 Lynxe 核心思想实现。

核心学习目标：
1. Func-Agent 模板化。
2. 模板可以发布为工具 / 服务。
3. 通过 serviceGroup + toolName 调用已发布的 Func-Agent。
4. 支持同步执行和异步执行。
5. 每次执行创建 MiniExecutionContext。
6. 按模板步骤顺序执行多个 Agent。
7. 每个步骤有独立 Agent 名称、指令、模型名、期望输出和工具白名单。
8. 每个步骤由 MiniDynamicAgent 执行，而不是简单一次 ChatClient.call。
9. MiniDynamicAgent 支持有限轮次的模型调用、工具调用、工具结果回填、终止信号。
10. 后端记录 AgentRun、StepRunRecord、ThinkActRecord、ToolCallRecord。
11. 页面可以查看模板、发布工具、执行任务、执行详情。
12. 项目保持小而完整，不实现复杂 MCP、复杂前端、浏览器自动化、多租户和生产级任务恢复。

技术栈：
- Java 17
- Spring Boot 3.x
- Spring Web MVC
- Spring Data JPA
- H2 Database
- Spring AI ChatClient
- Spring AI Tool Calling
- Spring AI Alibaba DashScope
- Thymeleaf
- Jackson
- CompletableFuture / @Async
- Maven

重要约束：
1. 项目应能本地启动。
2. 默认端口 18080。
3. H2 文件数据库路径：./data/mini-lynxe-v2-db。
4. DashScope API Key 从环境变量 AI_DASHSCOPE_API_KEY 读取。
5. 不要把 API Key 写入代码或数据库。
6. 不要实现危险工具，例如 Shell 执行、任意文件删除、任意 HTTP 请求、数据库写入工具。
7. ThinkActRecord 不记录模型私密推理链，只记录可展示的模型输出、动作摘要、工具参数、工具结果和 observation。
8. 工具白名单必须由后端强校验，不能只靠 Prompt。
9. 所有核心模块应有清晰包结构。
10. 优先实现可运行 MVP，再逐步增强，不要一次性塞入过多复杂抽象。

推荐包结构：
src/main/java/com/example/minilynxe/
- config
- template
- publish
- runtime
- executor
- orchestration
- agent
- tool
- recorder
- web

请先阅读当前仓库。如果是空仓库，请创建 Spring Boot Maven 项目骨架。不要一开始实现全部功能。请先给出你的分阶段开发计划，并等待我指定阶段后再开始写代码。
```

---

# 2. 项目总设计摘要 Prompt

当 Codex 需要重新理解项目时，可以发送这一段。

```text
请重新阅读当前仓库，并以 mini-lynxe-workstation-v2 的设计目标检查代码。

项目核心公式：

Mini-Lynxe v2 =
    FuncAgentTemplate
  + PublishedFuncAgent
  + MiniExecutionContext
  + ExecutorFacadeService
  + AsyncRunExecutor
  + AgentOrchestrator
  + MiniDynamicAgent
  + ToolRegistry
  + TerminateTool
  + ThinkActRecord
  + ToolCallRecord
  + Spring AI ChatClient
  + Spring AI Alibaba DashScope

核心运行链路：

POST /api/executor/executeByToolNameAsync
-> ExecutorController
-> ExecutorFacadeService
-> PublishedFuncAgentService 根据 serviceGroup + toolName 查找已发布工具
-> FuncAgentTemplateService 查找模板
-> ExecutionContextFactory 创建 MiniExecutionContext
-> ExecutionRecorder 创建 AgentRun，状态 PENDING
-> AsyncRunExecutor 后台执行
-> AgentOrchestrator 顺序执行步骤
-> MiniDynamicAgent 执行每一步
-> ToolRegistry / ToolCallDispatcher 解析和执行工具
-> ExecutionRecorder 记录 StepRunRecord、ThinkActRecord、ToolCallRecord
-> GET /api/executor/details/{runId} 查询执行详情

请检查当前代码是否符合以上结构。如果发现偏离，请列出问题和修正计划，不要立即大规模改动，先等我确认。
```

---

# 3. 阶段 0：创建基础工程

## 3.1 目标

创建一个可启动的 Spring Boot 项目骨架，并跑通基础健康检查。

## 3.2 给 Codex 的 Prompt

```text
请执行阶段 0：创建 mini-lynxe-workstation-v2 的基础工程。

如果当前仓库为空，请创建 Maven Spring Boot 项目；如果已有项目，请检查并补齐基础配置。

技术要求：
1. Java 17。
2. Spring Boot 3.x。
3. Maven。
4. 包名：com.example.minilynxe。
5. 主类：MiniLynxeApplication。
6. 默认端口：18080。
7. 添加基础依赖：
   - spring-boot-starter-web
   - spring-boot-starter-thymeleaf
   - spring-boot-starter-data-jpa
   - h2
   - spring-boot-starter-test
   - jackson
8. 暂时可以先不接 Spring AI，后续阶段再加。
9. 创建 application.yml。
10. 配置 H2 文件数据库：
    jdbc:h2:file:./data/mini-lynxe-v2-db
11. 开启 H2 Console：
    /h2-console
12. 创建一个简单首页 Controller 或 PageController，让访问 / 返回一个简单页面或字符串。
13. 创建 README.md，说明项目定位、启动方式、环境要求。

请创建或修改必要文件，并运行：
mvn test

验收标准：
1. 项目可以编译。
2. mvn test 通过。
3. 启动后访问 http://localhost:18080 能看到首页。
4. README 中说明 JDK 17+、Maven、启动命令。

完成后请列出：
- 创建 / 修改的文件
- 如何启动
- 测试结果
- 下一阶段建议
```

## 3.3 阶段验收清单

```text
[ ] pom.xml 存在
[ ] MiniLynxeApplication 存在
[ ] application.yml 存在
[ ] 端口为 18080
[ ] H2 配置存在
[ ] 首页可访问
[ ] mvn test 通过
```

---

# 4. 阶段 1：接入 Spring AI Alibaba DashScope

## 4.1 目标

让项目能通过 Spring AI ChatClient 调用 DashScope / Qwen 模型。

## 4.2 给 Codex 的 Prompt

```text
请执行阶段 1：接入 Spring AI Alibaba DashScope，并跑通一个最小 ChatClient 调用。

要求：
1. 在 pom.xml 中添加 Spring AI Alibaba DashScope 相关依赖。
2. 版本请使用一个合理的 Spring AI Alibaba 1.1.x 系列版本；如果版本不确定，请选择当前 Maven Central 可用版本，并在 README 中说明。
3. application.yml 中配置：
   spring.ai.dashscope.api-key: ${AI_DASHSCOPE_API_KEY}
   spring.ai.dashscope.chat.options.model: qwen-plus
4. 创建 config/ChatClientConfig.java：
   - 注入 ChatModel
   - 暴露 ChatClient Bean
5. 创建一个开发用 Controller：
   GET /api/dev/chat?message=hello
   用 ChatClient 调用模型并返回 content。
6. 如果没有配置 AI_DASHSCOPE_API_KEY，应返回清晰错误，而不是应用启动失败。若实际 starter 要求启动时必须有 key，请在 README 中说明。
7. 增加一个不依赖真实 API Key 的上下文加载测试。
8. 不要在测试中真实调用模型。

请注意：
- API Key 绝不能写入代码。
- 不要提交真实 Key。
- 如果依赖版本导致构建失败，请调整到可编译的版本。

完成后运行：
mvn test

完成后说明：
1. 添加了哪些依赖。
2. 如何设置 AI_DASHSCOPE_API_KEY。
3. 如何调用 /api/dev/chat。
4. 测试结果。
```

## 4.3 验收清单

```text
[ ] ChatClient Bean 存在
[ ] application.yml 包含 DashScope 配置
[ ] /api/dev/chat 存在
[ ] 无 API Key 时行为清晰
[ ] 测试不调用真实模型
[ ] mvn test 通过
```

---

# 5. 阶段 2：模板系统 template

## 5.1 目标

实现 FuncAgentTemplate 和 FuncAgentStep 的创建、查询、删除。

## 5.2 数据模型要求

### FuncAgentTemplate

字段：

```text
id
name
description
outputSpec
maxStepsPerAgent
createdAt
updatedAt
steps
```

### FuncAgentStep

字段：

```text
id
stepOrder
agentName
instruction
modelName
expectedOutput
allowedToolKeys
template
```

## 5.3 给 Codex 的 Prompt

```text
请执行阶段 2：实现 Func-Agent 模板系统。

请创建 template 包，包含 Entity、Repository、Service、Controller、DTO。

功能要求：
1. 创建 FuncAgentTemplate 实体。
2. 创建 FuncAgentStep 实体。
3. FuncAgentTemplate 与 FuncAgentStep 为一对多关系。
4. 步骤按 stepOrder 升序排列。
5. FuncAgentStep.allowedToolKeys 使用 @ElementCollection 存储。
6. 创建模板 API：
   POST /api/templates
7. 查询模板列表 API：
   GET /api/templates
8. 查询模板详情 API：
   GET /api/templates/{id}
9. 删除模板 API：
   DELETE /api/templates/{id}
10. 创建模板时应校验：
    - name 非空
    - steps 非空
    - stepOrder 不重复
    - agentName 非空
    - instruction 非空
    - maxStepsPerAgent 默认值为 3
11. 返回 DTO，不要直接返回 JPA Entity，避免懒加载和循环引用问题。
12. 增加单元或集成测试，覆盖创建和查询模板。

建议类：
- FuncAgentTemplate
- FuncAgentStep
- FuncAgentTemplateRepository
- FuncAgentStepRepository
- FuncAgentTemplateService
- FuncAgentTemplateController
- dto/CreateTemplateRequest
- dto/StepRequest
- dto/TemplateResponse
- dto/TemplateDetailResponse
- dto/StepResponse

请不要实现执行逻辑，本阶段只实现模板管理。

完成后运行：
mvn test

请输出：
1. 创建 / 修改文件。
2. API 示例。
3. 测试结果。
```

## 5.4 API 示例

创建模板：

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

## 5.5 验收清单

```text
[ ] 可创建模板
[ ] 可查询列表
[ ] 可查询详情
[ ] 可删除模板
[ ] 步骤顺序正确
[ ] DTO 无循环引用
[ ] 校验逻辑存在
[ ] mvn test 通过
```

---

# 6. 阶段 3：工具系统 tool

## 6.1 目标

实现工具注册、工具白名单、内置工具和工具列表 API。

## 6.2 工具命名规范

使用：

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

## 6.3 给 Codex 的 Prompt

```text
请执行阶段 3：实现工具系统。

目标：
实现 ToolRegistry、ToolDescriptor、内置工具和工具列表 API。当前阶段不要求完整 Spring AI Tool Calling 循环，只需要工具 Bean、注册表、白名单解析和基本工具方法可用。

请创建 tool 包。

必须实现：
1. ToolDescriptor record 或 class：
   - toolKey
   - serviceGroup
   - toolName
   - description
   - terminable
   - enabled

2. ToolRegistry：
   - 注册所有内置工具 Bean。
   - 根据 allowedToolKeys 返回 Object[] 工具 Bean。
   - listTools() 返回所有工具描述。
   - exists(toolKey) 判断工具是否存在。
   - validateAllowedToolKeys(List<String>) 校验工具是否存在。
   - isAllowed(toolKey, allowedToolKeys) 校验白名单。

3. 内置工具：
   - ObservationTools：builtin.observationTool
   - MarkdownTools：builtin.markdownTool
   - JsonTools：builtin.extractJsonTool
   - CalculatorTools：builtin.calculatorTool
   - TerminateTools：builtin.terminateTool
   - MockMcpTools：mockMcp.searchTool，可选但建议实现简单 mock

4. ToolController：
   GET /api/tools

5. CalculatorTools 要实现安全的简单四则运算。
   - 只允许数字、空格、+ - * / . ( )
   - 不允许任意脚本执行
   - 如果解析复杂，可以先实现非常受限的表达式计算，或者明确支持 a+b、a-b、a*b、a/b。
   - 不要使用 ScriptEngine 执行任意表达式，避免安全问题。

6. TerminateTools 暂时可以只返回 finalAnswer；后续阶段接入 ExecutionSignalService。

7. 创建测试：
   - listTools 包含内置工具。
   - resolveTools 能按白名单返回。
   - 未知工具校验失败。
   - calculatorTool 可以计算简单表达式。
   - calculatorTool 拒绝危险输入。

重要约束：
- 不要实现 Shell 工具。
- 不要实现任意 HTTP 请求工具。
- 不要实现文件删除工具。
- observationTool 不要命名为 thinkTool，避免误导为记录私密思维链。

完成后运行：
mvn test

完成后请说明：
1. 工具列表。
2. 工具白名单如何工作。
3. 测试结果。
```

## 6.4 验收清单

```text
[ ] ToolDescriptor 存在
[ ] ToolRegistry 存在
[ ] 内置工具存在
[ ] /api/tools 可用
[ ] 工具白名单校验存在
[ ] Calculator 安全受限
[ ] mvn test 通过
```

---

# 7. 阶段 4：发布系统 publish

## 7.1 目标

将模板发布为可调用工具。后续执行不直接用 templateId，而是通过 `serviceGroup + toolName` 调用。

## 7.2 给 Codex 的 Prompt

```text
请执行阶段 4：实现 PublishedFuncAgent 发布系统。

目标：
允许用户把 FuncAgentTemplate 发布成一个可调用工具。执行入口后续将通过 serviceGroup + toolName 找到 PublishedFuncAgent，再找到模板。

请创建 publish 包。

实体 PublishedFuncAgent 字段：
- id
- templateId
- toolName
- serviceGroup
- description
- parameterSchemaJson
- enabled
- publishedAt
- updatedAt

数据库要求：
- serviceGroup + toolName 唯一。

功能 API：
1. 发布模板：
   POST /api/published-agents
2. 查询发布工具列表：
   GET /api/published-agents
3. 查询发布工具详情：
   GET /api/published-agents/{id}
4. 启用 / 禁用：
   PATCH /api/published-agents/{id}/enabled
5. 删除发布：
   DELETE /api/published-agents/{id}
6. 根据 serviceGroup + toolName 查询启用的 PublishedFuncAgent，供执行模块调用。

校验要求：
1. templateId 必须存在。
2. serviceGroup 非空。
3. toolName 非空。
4. 同一个 serviceGroup 下 toolName 不可重复。
5. enabled 默认 true。
6. parameterSchemaJson 可以为空；如果非空，应校验是合法 JSON。

建议类：
- PublishedFuncAgent
- PublishedFuncAgentRepository
- PublishedFuncAgentService
- PublishController
- dto/PublishAgentRequest
- dto/PublishedAgentResponse
- dto/SetPublishedAgentEnabledRequest

测试要求：
- 可以发布已有模板。
- 不能发布不存在模板。
- 同名 toolName 在同 serviceGroup 下不能重复。
- 可以禁用并重新启用。
- 可以按 serviceGroup + toolName 查询 enabled 工具。

完成后运行：
mvn test

请输出：
1. 创建 / 修改文件。
2. API 示例。
3. 测试结果。
```

## 7.3 API 示例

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

## 7.4 验收清单

```text
[ ] PublishedFuncAgent 实体存在
[ ] 可发布模板
[ ] 可查询发布列表
[ ] 可启用/禁用
[ ] serviceGroup + toolName 唯一
[ ] templateId 存在性校验
[ ] JSON Schema 基本校验
[ ] mvn test 通过
```

---

# 8. 阶段 5：执行记录 recorder

## 8.1 目标

实现 Run、Step、ThinkAct、ToolCall 四级执行记录。

## 8.2 给 Codex 的 Prompt

```text
请执行阶段 5：实现执行记录系统 recorder。

目标：
为后续执行模块提供完整持久化记录能力。请实现 AgentRun、StepRunRecord、ThinkActRecord、ToolCallRecord，以及 ExecutionRecorder 和查询服务。

请创建 recorder 包。

枚举 RunStatus：
- PENDING
- RUNNING
- WAITING
- COMPLETED
- FAILED
- CANCELLED

实体 1：AgentRun
字段：
- id
- rootRunId
- parentRunId
- currentRunId
- runDepth
- templateId
- templateName
- publishedAgentId
- serviceGroup
- toolName
- status
- userInput
- inputParamsJson
- finalResult
- errorMessage
- startedAt
- finishedAt

实体 2：StepRunRecord
字段：
- id
- runId
- stepOrder
- agentName
- instruction
- modelName
- agentInput
- stepResult
- errorMessage
- status
- startedAt
- finishedAt

实体 3：ThinkActRecord
字段：
- id
- runId
- stepRunId
- roundIndex
- modelInput
- modelOutput
- actionType
- actionSummary
- observation
- status
- startedAt
- finishedAt

实体 4：ToolCallRecord
字段：
- id
- runId
- stepRunId
- thinkActRecordId
- toolKey
- serviceGroup
- toolName
- argumentsJson
- resultJson
- errorMessage
- terminable
- calledAt
- finishedAt

Repository：
- AgentRunRepository
- StepRunRecordRepository
- ThinkActRecordRepository
- ToolCallRecordRepository

ExecutionRecorder 方法建议：
- createPendingRun(context, template, published)
- markRunRunning(run)
- finishRun(run, finalResult)
- failRun(run, errorMessage)
- startStep(run, step, context)
- finishStep(stepRun, result)
- failStep(stepRun, errorMessage)
- startThinkAct(context, stepRun, roundIndex, modelInput)
- finishThinkActModelOutput(thinkAct, modelOutput)
- updateThinkActAction(thinkAct, actionType, actionSummary)
- updateThinkActObservation(thinkAct, observation)
- finishThinkAct(thinkAct)
- recordToolCall(...)
- failToolCall(...)

RunDetailQueryService：
- getRunDetail(runId)
- 返回 DTO，结构包含 run -> steps -> thinkActs -> toolCalls。

重要要求：
1. ThinkActRecord 不记录模型私密推理链。
2. 只记录可展示 modelOutput、actionSummary、observation。
3. 不要返回 JPA Entity，统一返回 DTO。
4. 查询详情时按 stepOrder、roundIndex、calledAt 排序。

测试：
- 创建 run。
- 创建 step。
- 创建 thinkAct。
- 创建 toolCall。
- getRunDetail 能组装树结构。

完成后运行：
mvn test

请输出：
1. 数据表 / 实体说明。
2. 查询详情 DTO 结构。
3. 测试结果。
```

## 8.3 验收清单

```text
[ ] AgentRun 存在
[ ] StepRunRecord 存在
[ ] ThinkActRecord 存在
[ ] ToolCallRecord 存在
[ ] ExecutionRecorder 存在
[ ] RunDetailQueryService 存在
[ ] 可组装详情树
[ ] mvn test 通过
```

---

# 9. 阶段 6：MiniExecutionContext runtime

## 9.1 目标

实现执行上下文，让 run、step、tool 之间传递统一上下文。

## 9.2 给 Codex 的 Prompt

```text
请执行阶段 6：实现 MiniExecutionContext 和 ExecutionContextFactory。

请创建 runtime 包。

MiniExecutionContext 字段：
- runId
- rootRunId
- parentRunId
- currentRunId
- templateId
- templateName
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

RequestSource 枚举：
- UI
- HTTP_REQUEST
- INTERNAL_TOOL
- TEST

ExecutionContextFactory 功能：
1. createRootContext(ExecuteToolRequest request, PublishedFuncAgent published, FuncAgentTemplate template)
2. 生成 runId。
3. rootRunId = runId。
4. currentRunId = runId。
5. parentRunId = null。
6. runDepth = 0。
7. requestSource 默认为 HTTP_REQUEST，如果请求提供则使用请求值。
8. inputParams 允许为空。
9. variables 初始化为空。
10. previousStepResults 初始化为空。
11. conversationId 如果没有提供，可以为空，不要强制生成。
12. 预留 createChildContext(...)，但可以暂时不使用。

请注意：
- MiniExecutionContext 不是 JPA Entity，只是运行时对象。
- 不要把它设计成全局单例。
- 不要把可变上下文存在 static Map。
- 每次执行都应该创建新的上下文。

测试：
- createRootContext 字段正确。
- 默认 requestSource 正确。
- inputParams 保留。
- previousStepResults 初始为空。

完成后运行：
mvn test。

请输出：
1. MiniExecutionContext 字段说明。
2. 上下文创建规则。
3. 测试结果。
```

## 9.3 验收清单

```text
[ ] MiniExecutionContext 存在
[ ] RequestSource 存在
[ ] ExecutionContextFactory 存在
[ ] rootRunId/currentRunId/runDepth 规则正确
[ ] 测试通过
```

---

# 10. 阶段 7：执行入口 executor

## 10.1 目标

实现通过 `serviceGroup + toolName` 同步 / 异步执行的入口，暂时可以不实现完整 MiniDynamicAgent 循环，先把执行链路串起来。

## 10.2 给 Codex 的 Prompt

```text
请执行阶段 7：实现执行入口 executor。

目标：
实现通过 serviceGroup + toolName 执行已发布 Func-Agent 的 API，包括同步执行和异步执行。当前阶段可以先让 Orchestrator 用占位逻辑执行步骤，下一阶段再接 MiniDynamicAgent。

请创建 executor 包。

DTO：
- ExecuteToolRequest
  - serviceGroup
  - toolName
  - input
  - inputParams
  - requestSource
  - conversationId
  - uploadKey

- RunSubmitResponse
  - runId
  - rootRunId
  - status
  - message

- RunResultResponse
  - runId
  - status
  - finalResult
  - errorMessage

Controller：
- ExecutorController

API：
1. POST /api/executor/executeByToolNameAsync
   - 根据 serviceGroup + toolName 找 PublishedFuncAgent
   - 找模板
   - 创建 MiniExecutionContext
   - 创建 AgentRun，状态 PENDING
   - 异步提交任务
   - 立即返回 runId

2. POST /api/executor/executeByToolNameSync
   - 同样查找 PublishedFuncAgent 和模板
   - 同步执行
   - 返回 finalResult

3. GET /api/executor/details/{runId}
   - 调用 RunDetailQueryService
   - 返回执行详情

Service：
- ExecutorFacadeService
- AsyncRunExecutor
- SyncRunExecutor

配置：
- AsyncConfig
- @EnableAsync
- ThreadPoolTaskExecutor Bean 名称：miniLynxeExecutor

当前阶段 Orchestrator 可以是简化版本：
- 遍历模板步骤。
- 每步创建 StepRunRecord。
- stepResult 暂时使用：
  "Mock result for step {stepOrder}: {agentName}"
- 汇总 finalResult。
- 写入 COMPLETED。

注意：
1. 本阶段重点是完整执行入口、runId、异步状态、详情查询。
2. 不要直接用 templateId 执行。
3. 必须通过 PublishedFuncAgent 执行。
4. 异步接口必须立即返回，不要阻塞等待模型。
5. 错误时 AgentRun.status = FAILED。

测试：
- 创建模板。
- 发布模板。
- 调用同步执行，返回 COMPLETED。
- 调用异步执行，返回 runId。
- 查询详情能看到步骤。
- 不存在 toolName 返回 404 或清晰错误。
- 禁用的 PublishedFuncAgent 不能执行。

完成后运行：
mvn test。

请输出：
1. API 示例。
2. 异步执行流程。
3. 测试结果。
```

## 10.3 验收清单

```text
[ ] ExecuteToolRequest 存在
[ ] ExecutorController 存在
[ ] 同步执行接口存在
[ ] 异步执行接口存在
[ ] 详情接口存在
[ ] 必须通过 published tool 执行
[ ] 异步接口立即返回 runId
[ ] mvn test 通过
```

---

# 11. 阶段 8：AgentOrchestrator 正式实现

## 11.1 目标

把占位执行改成真实的步骤编排结构，为 MiniDynamicAgent 接入做准备。

## 11.2 给 Codex 的 Prompt

```text
请执行阶段 8：正式实现 AgentOrchestrator 的步骤编排逻辑。

目标：
将上一阶段的占位 Orchestrator 改造成真实步骤编排器，但 MiniDynamicAgent 可以先用简化实现。重点是上下文传递、步骤记录、失败处理、终止处理。

请创建或完善 orchestration 包。

类：
- AgentOrchestrator
- MiniDynamicAgentFactory
- StepExecutionResult
- ExecutionSignalService

StepExecutionResult 字段：
- content
- success
- terminated
- finalResult
- errorMessage

ExecutionSignalService：
- markFinished(runId, finalAnswer)
- getFinalResult(runId)
- clear(runId)

AgentOrchestrator.execute(context, template, run) 逻辑：
1. markRunRunning(run)
2. 遍历 template.steps
3. startStep(run, step, context)
4. 使用 MiniDynamicAgentFactory 创建 Agent
5. 执行 agent.run(context, step, stepRun)
6. 成功：
   - finishStep
   - context.previousStepResults 添加结果
7. 失败：
   - failStep
   - failRun
   - 停止执行
8. 如果 result.terminated 或 context.finished：
   - finishRun(finalResult)
   - 停止后续步骤
9. 所有步骤完成：
   - 汇总 previousStepResults 作为 fallback finalResult
   - finishRun
10. finally 清理 signalService

MiniDynamicAgentFactory：
- 当前可返回一个 SimpleMiniDynamicAgent，下一阶段替换为真实循环。
- SimpleMiniDynamicAgent 可以基于 ChatClient 或 Mock 模式。
- 为了测试稳定，建议支持一个配置项或构造方式，让测试中使用 FakeAgent。

重要要求：
- Orchestrator 不直接调用 ChatClient。
- Orchestrator 不直接解析工具。
- Orchestrator 只负责编排和状态流转。
- Agent 失败必须让 run 失败。
- terminateTool 触发时必须停止后续步骤。

测试：
- 三步骤都成功。
- 第二步失败时第三步不执行。
- 第二步 terminated 时第三步不执行。
- previousStepResults 正确传递。
- run 最终状态正确。

完成后运行：
mvn test。

请输出：
1. Orchestrator 设计说明。
2. 失败和终止行为说明。
3. 测试结果。
```

## 11.3 验收清单

```text
[ ] AgentOrchestrator 存在
[ ] MiniDynamicAgentFactory 存在
[ ] StepExecutionResult 存在
[ ] ExecutionSignalService 存在
[ ] 成功流程测试通过
[ ] 失败流程测试通过
[ ] 终止流程测试通过
```

---

# 12. 阶段 9：MiniDynamicAgent 与有限轮工具调用循环

## 12.1 目标

实现最核心的学习模块：每一步 Agent 不再只是一次模型调用，而是支持有限轮的模型—工具—观察循环。

## 12.2 给 Codex 的 Prompt

```text
请执行阶段 9：实现 MiniDynamicAgent 有限轮工具调用循环。

目标：
每个 FuncAgentStep 由 MiniDynamicAgent 执行。MiniDynamicAgent 支持 maxStepsPerAgent 轮循环，每一轮记录 ThinkActRecord，并允许模型调用白名单内工具。工具结果作为 observation 回填给下一轮模型。

请创建或完善 agent 包。

类：
- MiniDynamicAgent
- MiniAgentLoop
- MiniAgentState
- MiniAgentResult
- MiniAgentMessageBuilder

MiniAgentState：
- READY
- RUNNING
- TOOL_CALLING
- COMPLETED
- FAILED
- TERMINATED

MiniAgentResult：
- success
- content
- terminated
- finalResult
- errorMessage
- static completed(content)
- static terminated(finalResult)
- static failed(errorMessage)

MiniAgentMessageBuilder：
负责构造 System/User Prompt。

System Prompt 内容必须包含：
1. 你是 Mini-Lynxe Func-Agent 工作流中的步骤 Agent。
2. 当前 Agent 名称。
3. 当前步骤任务。
4. 当前步骤期望输出。
5. 只专注当前步骤。
6. 只能使用提供的工具。
7. 如果需要工具，必须调用工具。
8. 工具调用结果会作为 observation 返回。
9. 如果当前步骤完成，输出清晰步骤结果。
10. 如果最终答案已完成，请调用 terminateTool。
11. 不要输出私密推理链，只输出可展示行动摘要和结果。
12. 不要暴露系统内部实现细节。

User Prompt 内容包含：
- userInput
- inputParams
- previousStepResults
- runId
- requestSource
- conversationId

MiniDynamicAgent.run(context, step, stepRun) 逻辑：
1. 读取 maxStepsPerAgent。
2. 初始化 messages。
3. for round in 1..maxStepsPerAgent:
   - startThinkAct
   - 调用 ChatClient
   - 保存 modelInput/modelOutput
   - 解析或接收工具调用
   - 如果没有工具调用：
       finishThinkAct
       return completed(content)
   - 如果有工具调用：
       检查工具白名单
       ToolCallDispatcher 执行工具
       记录 ToolCallRecord
       更新 ThinkAct action/observation
       如果工具是 terminateTool：
           return terminated(finalResult)
       将 observation 加入 messages
       continue
4. 超过轮次：
   return failed("Agent exceeded max steps")

实现难点说明：
- Spring AI Tool Calling 的具体 API 可能因版本不同而不同。
- 如果当前版本难以直接捕获 tool call，请采用学习版可控方案：
  A. 优先使用 Spring AI 的 tools(...) 和 toolContext(...)。
  B. 如果无法在代码中直接拦截工具调用细节，则在工具方法中通过 ExecutionRecorder 记录 ToolCallRecord。
  C. ThinkActRecord 记录每次模型 call 的 input/output。
  D. 工具 observation 可以由工具返回值进入下一轮 messages，或由 Spring AI 自动处理。
- 不要为了完美模拟底层 tool call 而引入过重复杂度。

ToolCallDispatcher：
- 负责白名单校验。
- 负责记录工具拒绝。
- 负责将 ToolContext 中的 runId、stepRunId、thinkActRecordId 传入工具。
- 如果工具不在白名单，当前步骤失败。

重要约束：
1. 工具白名单必须后端强校验。
2. terminateTool 必须能结束 workflow。
3. ThinkActRecord 不记录私密推理链。
4. 测试中不要真实调用大模型，应使用 FakeChatClient 或抽象接口。
5. 如果 ChatClient 难以 mock，请创建 LlmClientPort 接口：
   - RealSpringAiLlmClient
   - FakeLlmClient
   MiniDynamicAgent 依赖 LlmClientPort，而不是直接依赖 ChatClient。
6. 真实模型调用通过 RealSpringAiLlmClient 实现。

测试：
- FakeLlmClient 返回普通文本，Agent completed。
- FakeLlmClient 模拟工具调用，工具被执行。
- 未授权工具调用被拒绝。
- terminateTool 调用后 Agent terminated。
- 超过 maxStepsPerAgent 返回 failed。
- ThinkActRecord 和 ToolCallRecord 被记录。

完成后运行：
mvn test。

请输出：
1. MiniDynamicAgent 执行循环说明。
2. Spring AI Tool Calling 集成说明。
3. 测试结果。
4. 当前实现与真实 Lynxe 的差异。
```

## 12.3 验收清单

```text
[ ] MiniDynamicAgent 存在
[ ] MiniAgentLoop 存在或逻辑清晰
[ ] MiniAgentMessageBuilder 存在
[ ] MiniAgentResult 存在
[ ] 有限轮循环存在
[ ] ThinkActRecord 每轮记录
[ ] 工具调用记录存在
[ ] terminateTool 可终止
[ ] 未授权工具会失败
[ ] 测试不调用真实模型
```

---

# 13. 阶段 10：ToolContext 与 terminateTool 接入执行信号

## 13.1 目标

让工具方法能拿到 runId、stepRunId、thinkActRecordId，并让 terminateTool 能真正结束工作流。

## 13.2 给 Codex 的 Prompt

```text
请执行阶段 10：完善 ToolContext、ToolCallDispatcher 和 terminateTool 的执行信号接入。

目标：
工具调用时，工具方法应该能通过 ToolContext 获取：
- runId
- rootRunId
- stepRunId
- thinkActRecordId
- serviceGroup
- toolName
- requestSource

terminateTool 调用时应：
1. 记录 ToolCallRecord。
2. 调用 ExecutionSignalService.markFinished(runId, finalAnswer)。
3. 设置 context.finished = true。
4. 设置 context.finalResult = finalAnswer。
5. 让 AgentOrchestrator 停止后续步骤。

请检查并完善：
- ToolCallDispatcher
- TerminateTools
- ExecutionSignalService
- MiniDynamicAgent
- AgentOrchestrator
- ExecutionRecorder.recordToolCall

要求：
1. ToolContext 的 key 常量化，避免散落字符串。
2. 工具方法内部如果记录 ToolCallRecord，应避免重复记录。
   - 可以由 ToolCallDispatcher 统一记录。
   - 或工具方法只返回结果，由 Dispatcher 记录。
   - 如果由于 Spring AI 限制必须在工具方法里记录，也要保证不会重复记录。
3. terminateTool 是 terminable=true。
4. 如果 finalAnswer 为空，返回清晰错误。

测试：
- terminateTool 被调用后 run.completed。
- terminateTool 被调用后后续步骤不执行。
- ToolCallRecord.terminable = true。
- context.finalResult 正确。
- ExecutionSignalService.clear 在 run 结束后调用。

完成后运行：
mvn test。

请输出：
1. ToolContext key 列表。
2. terminateTool 终止流程。
3. 测试结果。
```

---

# 14. 阶段 11：运行详情 API 与页面

## 14.1 目标

实现 Thymeleaf 页面，能从 UI 使用整个系统。

## 14.2 给 Codex 的 Prompt

```text
请执行阶段 11：实现基础页面和执行详情可视化。

目标：
使用 Thymeleaf + 原生 HTML + 少量 Fetch API，实现一个简易工作站页面。不要使用 Vue/React。

页面：
1. 首页 /
   - 项目介绍
   - 模板列表入口
   - 创建模板入口
   - 发布工具入口
   - 执行工具入口

2. 模板列表 /templates
   - 展示模板名称、描述、步骤数、创建时间
   - 操作：查看、删除、发布

3. 创建模板 /templates/new
   - 第一版使用 JSON 文本框创建模板
   - 提供示例 JSON
   - 保存后跳转模板列表

4. 发布工具列表 /published-agents
   - 展示 serviceGroup、toolName、description、enabled
   - 操作：禁用/启用、删除

5. 发布工具 /published-agents/new
   - 选择模板
   - 输入 serviceGroup、toolName、description、parameterSchemaJson

6. 执行工具 /runs/new
   - 选择已发布工具
   - 输入 userInput
   - 输入 inputParams JSON
   - 按钮：同步执行
   - 按钮：异步执行
   - 异步执行后显示 runId 并跳转或提供详情链接

7. 执行详情 /runs/{runId}
   - 展示 run 基本信息
   - 展示输入
   - 展示每个 StepRunRecord
   - 展示每个 ThinkActRecord
   - 展示每个 ToolCallRecord
   - 展示 finalResult
   - 如果状态仍为 RUNNING，提供刷新按钮或简单轮询

后端：
- PageController
- 必要的页面路由
- 页面中通过 Fetch 调用已有 REST API

静态资源：
- static/app.css
- static/app.js

UI 要求：
1. 简洁即可，不追求美观。
2. 执行详情要突出层级：
   Run -> Steps -> ThinkActs -> ToolCalls。
3. JSON 字段要用 pre 显示。
4. 错误信息要清晰展示。
5. 不要引入复杂构建工具。

测试：
- PageController 能加载页面。
- 可选：使用 MockMvc 检查主要页面返回 200。

完成后运行：
mvn test。

请输出：
1. 页面列表。
2. 如何手动测试完整流程。
3. 测试结果。
```

## 14.3 验收清单

```text
[ ] 首页存在
[ ] 模板列表页面存在
[ ] 创建模板页面存在
[ ] 发布工具页面存在
[ ] 执行页面存在
[ ] 执行详情页面存在
[ ] 详情层级清晰
[ ] mvn test 通过
```

---

# 15. 阶段 12：端到端示例与种子数据

## 15.1 目标

提供文章总结助手和计算分析助手示例，降低手动测试成本。

## 15.2 给 Codex 的 Prompt

```text
请执行阶段 12：增加端到端示例和种子数据。

目标：
提供两个内置示例模板，并可一键初始化，方便学习和测试。

示例 1：文章总结助手
模板名称：文章总结助手
发布工具：writing.articleSummary
步骤：
1. 主题识别 Agent
   allowedToolKeys: builtin.observationTool
2. 观点提取 Agent
   allowedToolKeys: builtin.observationTool, builtin.extractJsonTool
3. 报告生成 Agent
   allowedToolKeys: builtin.markdownTool, builtin.terminateTool

示例 2：计算分析助手
模板名称：计算分析助手
发布工具：math.calcAnalysis
步骤：
1. 问题理解 Agent
   allowedToolKeys: builtin.observationTool
2. 计算 Agent
   allowedToolKeys: builtin.calculatorTool, builtin.observationTool
3. 答案生成 Agent
   allowedToolKeys: builtin.terminateTool

实现方式：
1. 创建 sample 或 bootstrap 包。
2. 提供 SampleDataInitializer。
3. 通过配置控制是否初始化：
   mini-lynxe.init-sample-data=true
4. 初始化应幂等：
   - 如果同名模板或同名发布工具已存在，不重复创建。
5. README 增加示例使用步骤。
6. 页面可展示示例模板和发布工具。

测试：
- 启动初始化后存在两个模板。
- 存在两个发布工具。
- 重复初始化不重复创建。
- 可以执行示例工具。

完成后运行：
mvn test。

请输出：
1. 示例数据说明。
2. 初始化配置说明。
3. 手动测试步骤。
4. 测试结果。
```

---

# 16. 阶段 13：错误处理与统一响应

## 16.1 目标

让 API 错误清晰、一致，适合学习和调试。

## 16.2 给 Codex 的 Prompt

```text
请执行阶段 13：完善错误处理和统一响应。

目标：
为模板、发布、执行、工具调用等模块增加清晰错误处理。

请实现：
1. exception 包。
2. 自定义异常：
   - NotFoundException
   - BadRequestException
   - ToolNotAllowedException
   - ToolNotFoundException
   - ExecutionFailedException
3. GlobalExceptionHandler：
   - 404: NotFoundException
   - 400: BadRequestException / ToolNotAllowedException / ToolNotFoundException
   - 500: 其他未处理异常
4. ErrorResponse DTO：
   - error
   - message
   - path
   - timestamp

要求：
1. 不要把完整堆栈返回给前端。
2. 日志中可以记录详细异常。
3. API 错误信息应适合学习者理解。
4. 执行中发生错误时，要同步更新 AgentRun / StepRunRecord 状态为 FAILED。
5. 工具不在白名单时，应有清晰错误：
   "Tool is not allowed in current step: xxx"

请检查现有 Controller，不要在每个 Controller 里散落 try/catch，能交给 GlobalExceptionHandler 的交给统一处理。

测试：
- 模板不存在返回 404。
- 发布工具不存在返回 404。
- 工具不在白名单返回 400。
- 非法 JSON Schema 返回 400。
- 执行异常会写入 run.errorMessage。

完成后运行：
mvn test。

请输出：
1. 错误响应格式。
2. 关键异常映射。
3. 测试结果。
```

---

# 17. 阶段 14：测试加固

## 17.1 目标

补齐核心模块测试，保证后续重构安全。

## 17.2 给 Codex 的 Prompt

```text
请执行阶段 14：测试加固。

目标：
为 mini-lynxe-workstation-v2 的核心模块补齐测试，确保功能稳定。

请先阅读当前测试覆盖情况，然后补充缺失测试。

必须覆盖：
1. TemplateService
   - 创建模板
   - 查询模板
   - 删除模板
   - stepOrder 重复校验
   - steps 为空校验

2. PublishedFuncAgentService
   - 发布模板
   - serviceGroup + toolName 唯一
   - 禁用后不可执行
   - parameterSchemaJson 非法校验

3. ToolRegistry
   - 工具列表
   - resolveTools
   - exists
   - validateAllowedToolKeys
   - calculatorTool 安全测试

4. ExecutionContextFactory
   - root context 创建
   - inputParams 保留
   - requestSource 默认值

5. ExecutionRecorder / RunDetailQueryService
   - run -> step -> thinkAct -> toolCall 详情树

6. AgentOrchestrator
   - 全成功
   - 步骤失败
   - terminate 提前结束
   - previousStepResults 传递

7. MiniDynamicAgent
   - 普通文本完成
   - 工具调用完成
   - terminateTool
   - 未授权工具
   - 超过 maxSteps

8. ExecutorController / ExecutorFacadeService
   - 同步执行
   - 异步执行
   - 查询详情
   - 不存在工具
   - 禁用工具

要求：
1. 测试不调用真实大模型。
2. 如果需要，请引入 FakeLlmClient 或测试配置。
3. 测试应尽量快速稳定。
4. 不要为了测试去放宽业务校验。
5. 使用 @SpringBootTest、@DataJpaTest、@WebMvcTest 或普通单元测试均可，选择合适方式。

完成后运行：
mvn test。

请输出：
1. 新增测试列表。
2. 当前测试覆盖的核心行为。
3. 测试结果。
4. 仍未覆盖的风险点。
```

---

# 18. 阶段 15：README 与学习文档

## 18.1 目标

完善项目文档，让它真正成为学习项目。

## 18.2 给 Codex 的 Prompt

```text
请执行阶段 15：完善 README 和学习文档。

目标：
让 mini-lynxe-workstation-v2 成为一个可学习、可运行、可对照 Lynxe 的项目。

请完善或创建：
1. README.md
2. DESIGN.md
3. API_EXAMPLES.md
4. LEARNING_GUIDE.md

README.md 必须包含：
- 项目定位
- 技术栈
- 环境要求
- 如何设置 AI_DASHSCOPE_API_KEY
- 如何启动
- 如何访问 H2
- 如何初始化示例数据
- 如何执行文章总结助手
- 如何执行计算分析助手
- 常见问题

DESIGN.md 必须包含：
- 总体架构
- 核心模块说明
- 执行流程
- 数据模型
- MiniExecutionContext 设计
- MiniDynamicAgent 设计
- 工具系统设计
- 执行记录设计
- 与 Lynxe 概念映射

API_EXAMPLES.md 必须包含：
- 创建模板 curl
- 发布模板 curl
- 查询工具 curl
- 同步执行 curl
- 异步执行 curl
- 查询详情 curl

LEARNING_GUIDE.md 必须包含：
- 推荐阅读顺序
- 第一阶段：理解模板
- 第二阶段：理解发布工具
- 第三阶段：理解执行上下文
- 第四阶段：理解 MiniDynamicAgent
- 第五阶段：理解执行记录
- 第六阶段：对照 Lynxe 原项目

要求：
1. 文档使用中文。
2. 代码块和 curl 示例完整可复制。
3. 不要夸大项目能力。
4. 明确说明本项目不是生产级平台。
5. 明确说明哪些能力是 Mock 或简化实现。

完成后运行：
mvn test，确保文档修改没有破坏项目。

请输出：
1. 文档文件列表。
2. 每个文档的用途。
3. 测试结果。
```

---

# 19. 阶段 16：最终全链路验收

## 19.1 目标

让 Codex 对整个项目做一次完整验收和修复。

## 19.2 给 Codex 的 Prompt

```text
请执行阶段 16：最终全链路验收。

目标：
请像项目维护者一样，对 mini-lynxe-workstation-v2 做一次完整验收。发现问题请修复；无法修复的问题请明确记录。

验收流程：
1. 阅读 README.md、DESIGN.md、LEARNING_GUIDE.md。
2. 检查项目是否符合设计目标。
3. 运行 mvn test。
4. 检查应用是否可以启动。
5. 检查核心 API 是否存在：
   - POST /api/templates
   - GET /api/templates
   - POST /api/published-agents
   - GET /api/published-agents
   - GET /api/tools
   - POST /api/executor/executeByToolNameSync
   - POST /api/executor/executeByToolNameAsync
   - GET /api/executor/details/{runId}
6. 检查页面是否存在：
   - /
   - /templates
   - /templates/new
   - /published-agents
   - /published-agents/new
   - /runs/new
   - /runs/{runId}
7. 检查示例数据是否可初始化。
8. 检查文章总结助手是否可执行。
9. 检查计算分析助手是否可执行。
10. 检查执行详情是否包含：
    - AgentRun
    - StepRunRecord
    - ThinkActRecord
    - ToolCallRecord
    - finalResult

重点检查：
1. 是否还有直接通过 templateId 执行的主流程。如果有，请保留为开发辅助接口或移除，主流程必须是 serviceGroup + toolName。
2. 是否有工具白名单绕过风险。
3. 是否有真实 API Key 泄露风险。
4. 是否有危险工具。
5. 测试是否调用真实模型。
6. ThinkActRecord 是否记录了不应记录的私密推理链。
7. 异步执行是否真的立即返回。
8. terminateTool 是否能停止后续步骤。

如果发现问题：
- 小问题直接修复。
- 结构性问题先列出修复计划，再进行谨慎修改。
- 不要引入大而复杂的新框架。

最终输出：
1. 验收结论。
2. 已修复问题列表。
3. 仍存在的已知限制。
4. 如何运行完整手动测试。
5. mvn test 结果。
```

---

# 20. 常用 Codex 纠偏 Prompt

## 20.1 当 Codex 想一次性做太多时

```text
请停止扩大范围。当前只实现本阶段要求，不要提前实现后续阶段能力。

请遵守：
1. 不要引入 Vue/React。
2. 不要引入复杂工作流引擎。
3. 不要实现真实 MCP。
4. 不要实现文件上传。
5. 不要实现浏览器自动化。
6. 不要实现多租户权限系统。
7. 不要把当前阶段变成生产级平台。

请重新阅读当前阶段 Prompt，只完成其中列出的验收项。
```

## 20.2 当 Codex 写出危险工具时

```text
请立即移除或禁用危险工具。

本学习项目禁止实现：
1. Shell 执行工具。
2. 任意文件删除工具。
3. 任意 HTTP 请求工具。
4. 任意数据库写入工具。
5. 浏览器自动化工具。
6. 能读取系统敏感环境变量的工具。

如果需要演示外部工具，请使用 MockMcpTools，返回固定 mock 数据即可。
```

## 20.3 当 Codex 把 ThinkAct 写成私密思维链时

```text
请修正 ThinkActRecord 的语义。

ThinkActRecord 不记录模型私密推理链。它只记录可展示、可审计的信息：
1. modelInput 摘要或完整 prompt，视实现而定。
2. modelOutput，即模型实际可见输出。
3. actionType。
4. actionSummary。
5. 工具参数。
6. 工具结果。
7. observation。

请不要使用 chainOfThought、reasoningTrace、hiddenThought 等字段名。
请不要要求模型输出隐藏推理过程。
```

## 20.4 当 Codex 直接用 templateId 执行主流程时

```text
请修正执行入口。

本项目 v2 的主流程不是通过 templateId 直接执行，而是：
serviceGroup + toolName
-> PublishedFuncAgent
-> FuncAgentTemplate
-> MiniExecutionContext
-> AgentRun
-> AgentOrchestrator

可以保留 templateId 执行作为 dev-only 辅助接口，但主 API 和页面必须通过 PublishedFuncAgent 执行。
```

## 20.5 当 Codex 忘记测试不应调用真实模型时

```text
请修正测试设计。

所有自动化测试都不能调用真实大模型，也不能依赖 AI_DASHSCOPE_API_KEY。

请引入或使用 FakeLlmClient / MockChatClient / 测试配置，使测试稳定、快速、可离线运行。

真实 ChatClient 只在手动测试或 dev endpoint 中使用。
```

## 20.6 当 Codex 引入过多抽象时

```text
请简化当前设计。

这是学习项目，不是生产平台。请优先保持：
1. 类少而清晰。
2. 模块边界明确。
3. 能运行、能测试、能阅读。
4. 不引入不必要的接口层、工厂层、插件系统。

只有这些抽象是核心必要的：
- FuncAgentTemplate
- PublishedFuncAgent
- MiniExecutionContext
- ExecutorFacadeService
- AgentOrchestrator
- MiniDynamicAgent
- ToolRegistry
- ExecutionRecorder
```

---

# 21. 代码质量要求 Prompt

每隔几个阶段，可以让 Codex 执行一次代码质量检查。

```text
请对当前代码做一次代码质量检查，但不要大规模重构。

检查点：
1. 包结构是否符合设计。
2. Controller 是否过胖。
3. Service 是否职责清晰。
4. JPA Entity 是否直接暴露给前端。
5. DTO 是否清晰。
6. 异常处理是否统一。
7. 测试是否不调用真实模型。
8. 工具白名单是否后端强校验。
9. 是否存在危险工具。
10. 是否有 API Key 泄露。
11. 是否存在明显循环依赖。
12. 是否存在 static 可变全局状态导致并发问题。
13. 日志是否包含敏感信息。
14. README 是否仍然准确。

请输出：
1. 问题列表，按高/中/低优先级分类。
2. 建议修复方案。
3. 只修复高优先级且风险低的问题。
4. 修复后运行 mvn test。
```

---

# 22. Git 提交建议 Prompt

如果你希望 Codex 按阶段提交，可以使用：

```text
请根据当前阶段的改动生成一个清晰的 Git commit message。

要求：
1. 使用英文 Conventional Commit 格式。
2. 标题不超过 72 字符。
3. Body 用 bullet list 总结关键改动。
4. 说明测试结果。
5. 不要真的执行 git commit，除非我明确要求。
```

示例：

```text
feat(executor): add published agent async execution flow

- Add PublishedFuncAgent lookup by service group and tool name
- Add ExecutorFacadeService for sync and async execution
- Add AgentRun creation and run detail query API
- Add integration tests for sync and async execution

Tests:
- mvn test
```

---

# 23. 最小可运行 MVP 范围

如果开发过程中时间有限，优先完成以下 MVP：

```text
1. Spring Boot 项目可启动。
2. 模板可创建。
3. 工具可列出。
4. 模板可发布为工具。
5. 可通过 serviceGroup + toolName 同步执行。
6. 可通过 serviceGroup + toolName 异步执行。
7. 可查询 run 详情。
8. 执行详情包含 StepRunRecord。
9. 至少有简化 ThinkActRecord。
10. terminateTool 可终止。
11. README 有完整手动测试步骤。
```

可以暂缓：

```text
1. MockMcpTools。
2. 复杂页面样式。
3. 完整 JSON Schema 校验。
4. SSE。
5. SubFuncAgentTool。
6. MockConversationMemory。
7. MockFileContext。
```

---

# 24. 推荐最终项目学习路径

项目实现完成后，建议按下面顺序阅读源码：

```text
1. README.md
2. DESIGN.md
3. template/FuncAgentTemplate.java
4. template/FuncAgentStep.java
5. publish/PublishedFuncAgent.java
6. executor/ExecutorController.java
7. executor/ExecutorFacadeService.java
8. runtime/MiniExecutionContext.java
9. orchestration/AgentOrchestrator.java
10. agent/MiniDynamicAgent.java
11. tool/ToolRegistry.java
12. tool/TerminateTools.java
13. recorder/ExecutionRecorder.java
14. recorder/RunDetailQueryService.java
15. web/PageController.java
```

阅读时重点理解：

```text
模板如何定义能力
发布如何暴露能力
执行如何找到模板
上下文如何贯穿执行
Agent 如何调用工具
工具如何返回 observation
terminateTool 如何结束工作流
记录如何形成可视化执行树
```

---

# 25. 最终给 Codex 的总验收 Prompt

项目全部完成后，最后发送：

```text
请作为严格代码审查者，对 mini-lynxe-workstation-v2 做最终验收。

请回答：
1. 这个项目是否实现了学习版 Lynxe 的核心目标？
2. Func-Agent 模板是否清晰？
3. PublishedFuncAgent 是否正确表达“发布为工具”？
4. 是否所有主执行入口都通过 serviceGroup + toolName？
5. MiniExecutionContext 是否贯穿 run、step、tool？
6. MiniDynamicAgent 是否真的不是简单一次 ChatClient.call？
7. 工具白名单是否后端强校验？
8. terminateTool 是否可以终止工作流？
9. ThinkActRecord 是否避免记录私密推理链？
10. 自动化测试是否避免真实模型调用？
11. 页面是否足够支撑学习和调试？
12. 文档是否能指导新学习者启动和理解项目？

请给出：
- 通过项
- 未通过项
- 必须修复项
- 可选改进项
- 最终学习价值评分，满分 10 分
```

---

# 26. 附录：完整端到端手动测试脚本思路

实现完成后，可以使用如下流程手动测试。

## 26.1 启动

```bash
export AI_DASHSCOPE_API_KEY=your_api_key_here
mvn spring-boot:run
```

访问：

```text
http://localhost:18080
```

## 26.2 创建模板

调用：

```text
POST /api/templates
```

创建“文章总结助手”。

## 26.3 发布模板

调用：

```text
POST /api/published-agents
```

发布为：

```text
writing.articleSummary
```

## 26.4 异步执行

调用：

```text
POST /api/executor/executeByToolNameAsync
```

请求：

```json
{
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "input": "请总结以下文章：这里是一段很长的文章……",
  "inputParams": {
    "article": "这里是一段很长的文章……"
  },
  "requestSource": "HTTP_REQUEST",
  "conversationId": "demo-conv-001"
}
```

返回：

```json
{
  "runId": "xxx",
  "rootRunId": "xxx",
  "status": "PENDING",
  "message": "Task submitted"
}
```

## 26.5 查询详情

调用：

```text
GET /api/executor/details/{runId}
```

检查：

```text
AgentRun.status = COMPLETED
steps.length >= 3
每步有 StepRunRecord
至少部分步骤有 ThinkActRecord
工具调用时有 ToolCallRecord
finalResult 非空
```

---

# 27. 附录：核心防跑偏原则

请在每次大任务前提醒 Codex：

```text
这是学习项目，不是生产项目。
优先小而完整。
优先可读、可测、可运行。
不要实现危险工具。
不要过度设计。
不要跳过测试。
不要绕过 PublishedFuncAgent。
不要把 ThinkActRecord 变成私密思维链记录。
不要让自动化测试调用真实大模型。
```
