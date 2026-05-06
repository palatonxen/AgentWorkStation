# Mini-Lynxe Workstation v2 项目设计与开发文档

> 项目定位：一个基于 **Spring Boot + Spring AI + Spring AI Alibaba** 的轻量级 Java Func-Agent / 多 Agent 工作站学习项目。  
> 设计目标：在保持项目足够小、可独立完成的前提下，更准确地复现 Lynxe 的核心理念：**Func-Agent 模板化、发布为工具/服务、异步执行、ExecutionContext 上下文传播、动态工具调用、多轮 Agent 执行、执行轨迹持久化与可视化**。

---

## 1. 项目概述

### 1.1 项目名称

```text
mini-lynxe-workstation-v2
```

### 1.2 一句话定义

Mini-Lynxe Workstation v2 是一个简化版 Java Func-Agent 工作站：用户可以创建 Func-Agent 模板，将模板发布为可调用工具，通过同步或异步接口执行该工具；系统会为每次执行创建上下文，按步骤驱动轻量动态 Agent 调用模型与工具，并记录完整 Think-Act-Tool 执行轨迹。

### 1.3 相比 v1 的核心改进

v1 学习版的核心是：

```text
模板 + 多步骤 + 工具白名单 + 执行记录
```

v2 在此基础上新增 5 个 Lynxe 对齐模块：

```text
PublishedFuncAgent   // Func-Agent 发布为工具/服务
MiniExecutionContext // 执行上下文传播
AsyncRunExecutor     // 异步执行与状态查询
MiniDynamicAgent     // 单步骤 Agent 多轮 Think-Act-Tool 循环
ThinkActRecord       // 更细粒度执行轨迹
```

### 1.4 学习目标

完成本项目后，学习者应能理解并实现：

- Spring Boot 单体 AI 工作站的基本组织方式
- Spring AI ChatClient 调用大模型
- Spring AI Tool Calling 工具调用机制
- Spring AI Alibaba DashScope 模型接入
- Func-Agent 模板是什么
- Func-Agent 如何被发布成工具或服务
- 多步骤 Agent 如何按模板执行
- 每一步 Agent 如何拥有独立工具白名单
- 一个 Agent 如何进行有限轮次的工具调用循环
- ExecutionContext 如何在 Run、Step、Tool 之间传递
- 异步执行如何返回 runId 并通过接口查询详情
- ThinkActRecord / ToolCallRecord 如何记录执行轨迹
- 为什么 Agent 工作站比普通 ChatBot 更工程化

### 1.5 明确不做什么

为了保持项目可控，v2 仍然不做生产级复杂能力：

- 不做真实 MCP 集成，只保留 Mock MCP 扩展位
- 不做复杂文件系统工具，只保留可选 MockFileContext
- 不做浏览器自动化
- 不做复杂 Vue 工作台
- 不做多租户、权限、用户系统
- 不做完整任务恢复和分布式调度
- 不做复杂 Token 压缩
- 不做 Agent 市场
- 不做真实服务网关注册中心
- 不做复杂并行 DAG，仅做顺序步骤执行

---

## 2. 核心理念

### 2.1 从 ChatBot 到 Func-Agent

普通 ChatBot：

```text
用户输入
↓
模型回答
```

Mini-Lynxe v2：

```text
用户输入 / 参数
↓
调用已发布的 Func-Agent 工具
↓
创建 MiniExecutionContext
↓
按模板执行多个步骤
↓
每个步骤启动 MiniDynamicAgent
↓
Agent 在有限轮次内调用工具
↓
工具结果回传给 Agent
↓
TerminateTool / 最后步骤产生最终结果
↓
记录 Plan / Step / ThinkAct / ToolCall
↓
页面查看执行详情
```

### 2.2 Func-Agent 是什么

在本项目中：

```text
Func-Agent = 可发布、可调用、可追踪的 AI 功能模板
```

它由以下部分组成：

```text
FuncAgentTemplate
├── 基本信息：名称、描述、参数定义
├── 多个步骤：FuncAgentStep
├── 每步 Agent 指令
├── 每步模型配置
├── 每步工具白名单
└── 最终输出规则
```

### 2.3 PublishedFuncAgent 是什么

v1 中模板只能通过 `templateId` 执行。v2 增加发布层：

```text
FuncAgentTemplate 设计能力
PublishedFuncAgent 暴露能力
```

例如：

```text
模板：文章总结助手
发布工具：articleSummary
服务分组：writing
调用方式：executeByToolNameAsync("articleSummary")
```

这可以帮助学习 Lynxe 的重要思想：**Func-Agent 不只是页面上的流程模板，也可以成为其他系统或其他 Agent 可调用的工具。**

### 2.4 MiniDynamicAgent 是什么

v1 中每一步只调用一次 ChatClient。v2 中每一步由 `MiniDynamicAgent` 执行，支持有限轮次：

```text
Round 1: 模型思考并决定是否调用工具
Round 2: 工具结果进入上下文，模型继续判断
Round 3: 生成步骤结果或调用 terminateTool
```

这不是完整的 ReAct 框架，但足以学习：

```text
模型输出
工具调用
工具结果
再次模型调用
终止信号
执行轨迹记录
```

### 2.5 ExecutionContext 是什么

ExecutionContext 是一次执行的工程上下文，不只是 Prompt 字符串。

它记录：

- 当前 runId
- rootRunId
- parentRunId
- currentRunId
- 当前步骤 ID
- toolCallId
- requestSource
- conversationId
- runDepth
- uploaded / mock file context
- 参数变量
- 前序步骤结果

v2 的关键学习点是：**Agent 系统的核心不只是 Prompt，而是 Prompt 背后的上下文管理。**

---

## 3. 技术栈

### 3.1 后端

| 技术 | 用途 |
|---|---|
| Java 17 | 基础语言版本 |
| Spring Boot 3.x | Web 应用框架 |
| Spring Web MVC | REST API 与页面请求 |
| Spring Data JPA | 持久化 |
| H2 Database | 本地学习数据库 |
| Spring AI ChatClient | 大模型调用 |
| Spring AI Tool Calling | Java 工具调用机制 |
| Spring AI Alibaba DashScope | 接入 Qwen / DashScope |
| Thymeleaf | 简易服务端页面 |
| Jackson | JSON 序列化 |
| CompletableFuture | 异步执行 |
| Lombok，可选 | 减少样板代码 |

### 3.2 前端

继续保持低复杂度：

```text
Thymeleaf + 原生 HTML + Fetch API
```

页面只做：

- 模板列表
- 模板创建
- 模板发布
- 发布工具列表
- 执行工具
- 查询执行状态
- 展示执行详情
- 展示 ThinkAct / ToolCall 轨迹

### 3.3 数据库

默认使用 H2 文件数据库：

```text
./data/mini-lynxe-v2-db
```

---

## 4. 总体架构

### 4.1 架构图

```text
Browser UI
  │
  ▼
Spring MVC Controller
  │
  ├── TemplateController
  ├── PublishController
  ├── ExecutorController
  ├── RunController
  ├── ToolController
  └── PageController
  │
  ▼
Application Services
  │
  ├── FuncAgentTemplateService
  ├── PublishedFuncAgentService
  ├── ExecutorFacadeService
  ├── AsyncRunExecutor
  ├── AgentOrchestrator
  ├── MiniDynamicAgentFactory
  ├── ToolRegistry
  ├── ExecutionContextFactory
  ├── ExecutionRecorder
  └── ExecutionSignalService
  │
  ▼
Agent Runtime
  │
  ├── MiniExecutionContext
  ├── MiniDynamicAgent
  ├── MiniAgentLoop
  ├── ToolCallDispatcher
  └── TerminateTool
  │
  ▼
Spring AI / Spring AI Alibaba
  │
  ├── ChatClient
  ├── DashScope ChatModel
  └── Tool Calling
  │
  ▼
JPA Repositories
  │
  ▼
H2 Database
```

### 4.2 核心运行链路

```text
POST /api/executor/executeByToolNameAsync
↓
ExecutorController
↓
ExecutorFacadeService
↓
PublishedFuncAgentService 根据 toolName 找模板
↓
ExecutionContextFactory 创建 MiniExecutionContext
↓
ExecutionRecorder 创建 AgentRun
↓
AsyncRunExecutor 后台执行
↓
AgentOrchestrator 顺序执行步骤
↓
MiniDynamicAgent 执行单步骤多轮循环
↓
ToolCallDispatcher 调用工具
↓
ExecutionRecorder 记录 ThinkActRecord / ToolCallRecord
↓
GET /api/executor/details/{runId} 查询详情
```

---

## 5. 模块设计

### 5.1 template 模块

职责：

- 创建 Func-Agent 模板
- 查询模板列表
- 查询模板详情
- 删除模板
- 管理步骤
- 保存参数定义与输出规则

核心类：

```text
FuncAgentTemplate
FuncAgentStep
TemplateParameter
FuncAgentTemplateRepository
FuncAgentStepRepository
FuncAgentTemplateService
FuncAgentTemplateController
```

### 5.2 publish 模块

职责：

- 将模板发布为可调用工具
- 管理 toolName、serviceGroup、描述、参数 Schema
- 启用 / 禁用发布工具
- 根据 toolName 反查模板

核心类：

```text
PublishedFuncAgent
PublishedFuncAgentRepository
PublishedFuncAgentService
PublishController
```

### 5.3 runtime 模块

职责：

- 创建执行上下文
- 管理 runId / rootRunId / parentRunId
- 管理 requestSource / conversationId
- 保存变量、步骤结果、工具结果

核心类：

```text
MiniExecutionContext
ExecutionContextFactory
RequestSource
RunDepthPolicy
```

### 5.4 executor 模块

职责：

- 提供同步 / 异步执行入口
- 根据 toolName 查找 PublishedFuncAgent
- 调用 Orchestrator
- 返回 runId 或最终结果

核心类：

```text
ExecutorFacadeService
AsyncRunExecutor
SyncRunExecutor
ExecutorController
```

### 5.5 orchestration 模块

职责：

- 根据模板顺序执行步骤
- 为每个步骤构造 MiniDynamicAgent
- 维护步骤间上下文传递
- 处理失败、终止、最终结果

核心类：

```text
AgentOrchestrator
MiniDynamicAgentFactory
StepExecutionResult
ExecutionSignalService
```

### 5.6 agent 模块

职责：

- 执行单步骤 Agent
- 支持有限轮次模型调用
- 支持工具调用与工具结果回填
- 支持 TerminateTool 终止
- 记录 ThinkAct 轨迹

核心类：

```text
MiniDynamicAgent
MiniAgentLoop
MiniAgentState
MiniAgentMessageBuilder
MiniAgentResult
```

### 5.7 tool 模块

职责：

- 定义内置工具
- 注册工具
- 根据 serviceGroup + toolName 解析工具
- 支持工具白名单
- 统一记录工具调用

核心类：

```text
ToolRegistry
ToolDescriptor
ToolCallDispatcher
ToolExecutionResult
BuiltInToolProvider
ObservationTools
MarkdownTools
JsonTools
CalculatorTools
TerminateTools
MockMcpTools
```

### 5.8 recorder 模块

职责：

- 记录 Run
- 记录 Step
- 记录 ThinkAct
- 记录 ToolCall
- 记录失败与终止
- 查询执行详情树

核心类：

```text
ExecutionRecorder
RunDetailQueryService
AgentRun
StepRunRecord
ThinkActRecord
ToolCallRecord
```

### 5.9 web 模块

职责：

- 首页
- 模板列表
- 模板创建
- 发布工具列表
- 执行页面
- 执行详情页面

核心类：

```text
PageController
```

---

## 6. 推荐目录结构

```text
mini-lynxe-workstation-v2/
├── pom.xml
├── README.md
├── DESIGN.md
│
├── src/main/java/com/example/minilynxe/
│   ├── MiniLynxeApplication.java
│   │
│   ├── config/
│   │   ├── ChatClientConfig.java
│   │   ├── AsyncConfig.java
│   │   └── JacksonConfig.java
│   │
│   ├── template/
│   │   ├── FuncAgentTemplate.java
│   │   ├── FuncAgentStep.java
│   │   ├── TemplateParameter.java
│   │   ├── FuncAgentTemplateRepository.java
│   │   ├── FuncAgentStepRepository.java
│   │   ├── FuncAgentTemplateService.java
│   │   ├── FuncAgentTemplateController.java
│   │   └── dto/
│   │
│   ├── publish/
│   │   ├── PublishedFuncAgent.java
│   │   ├── PublishedFuncAgentRepository.java
│   │   ├── PublishedFuncAgentService.java
│   │   ├── PublishController.java
│   │   └── dto/
│   │
│   ├── runtime/
│   │   ├── MiniExecutionContext.java
│   │   ├── ExecutionContextFactory.java
│   │   ├── RequestSource.java
│   │   └── RunDepthPolicy.java
│   │
│   ├── executor/
│   │   ├── ExecutorController.java
│   │   ├── ExecutorFacadeService.java
│   │   ├── AsyncRunExecutor.java
│   │   └── SyncRunExecutor.java
│   │
│   ├── orchestration/
│   │   ├── AgentOrchestrator.java
│   │   ├── MiniDynamicAgentFactory.java
│   │   ├── StepExecutionResult.java
│   │   └── ExecutionSignalService.java
│   │
│   ├── agent/
│   │   ├── MiniDynamicAgent.java
│   │   ├── MiniAgentLoop.java
│   │   ├── MiniAgentState.java
│   │   ├── MiniAgentResult.java
│   │   └── MiniAgentMessageBuilder.java
│   │
│   ├── tool/
│   │   ├── ToolRegistry.java
│   │   ├── ToolDescriptor.java
│   │   ├── ToolCallDispatcher.java
│   │   ├── ToolExecutionResult.java
│   │   ├── ObservationTools.java
│   │   ├── MarkdownTools.java
│   │   ├── JsonTools.java
│   │   ├── CalculatorTools.java
│   │   ├── TerminateTools.java
│   │   ├── MockMcpTools.java
│   │   └── ToolController.java
│   │
│   ├── recorder/
│   │   ├── AgentRun.java
│   │   ├── StepRunRecord.java
│   │   ├── ThinkActRecord.java
│   │   ├── ToolCallRecord.java
│   │   ├── RunStatus.java
│   │   ├── AgentRunRepository.java
│   │   ├── StepRunRecordRepository.java
│   │   ├── ThinkActRecordRepository.java
│   │   ├── ToolCallRecordRepository.java
│   │   ├── ExecutionRecorder.java
│   │   └── RunDetailQueryService.java
│   │
│   └── web/
│       └── PageController.java
│
└── src/main/resources/
    ├── application.yml
    ├── templates/
    │   ├── index.html
    │   ├── template-list.html
    │   ├── template-new.html
    │   ├── publish-list.html
    │   ├── publish-new.html
    │   ├── run-new.html
    │   └── run-detail.html
    └── static/
        ├── app.css
        └── app.js
```

---

## 7. 数据模型设计

### 7.1 FuncAgentTemplate

表示一个 Func-Agent 模板。

```java
@Entity
@Table(name = "func_agent_template")
public class FuncAgentTemplate {

    @Id
    private String id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(length = 1000)
    private String outputSpec;

    private Integer maxStepsPerAgent = 3;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stepOrder asc")
    private List<FuncAgentStep> steps = new ArrayList<>();
}
```

新增字段：

| 字段 | 含义 |
|---|---|
| outputSpec | 最终输出要求 |
| maxStepsPerAgent | 每个 MiniDynamicAgent 最大循环轮次 |

---

### 7.2 FuncAgentStep

```java
@Entity
@Table(name = "func_agent_step")
public class FuncAgentStep {

    @Id
    private String id;

    @Column(nullable = false)
    private Integer stepOrder;

    @Column(nullable = false, length = 200)
    private String agentName;

    @Column(nullable = false, length = 4000)
    private String instruction;

    @Column(length = 100)
    private String modelName;

    @Column(length = 1000)
    private String expectedOutput;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
        name = "func_agent_step_tool",
        joinColumns = @JoinColumn(name = "step_id")
    )
    @Column(name = "tool_key")
    private List<String> allowedToolKeys = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id")
    private FuncAgentTemplate template;
}
```

说明：

```text
allowedToolKeys 建议使用 serviceGroup.toolName 格式
例如：builtin.markdownTool、builtin.terminateTool、mockMcp.searchTool
```

---

### 7.3 PublishedFuncAgent

表示一个已发布的 Func-Agent 工具。

```java
@Entity
@Table(name = "published_func_agent")
public class PublishedFuncAgent {

    @Id
    private String id;

    @Column(nullable = false)
    private String templateId;

    @Column(nullable = false, length = 100)
    private String toolName;

    @Column(nullable = false, length = 100)
    private String serviceGroup;

    @Column(length = 1000)
    private String description;

    @Column(length = 4000)
    private String parameterSchemaJson;

    private Boolean enabled;

    private LocalDateTime publishedAt;

    private LocalDateTime updatedAt;
}
```

唯一约束：

```text
serviceGroup + toolName 唯一
```

示例：

```json
{
  "templateId": "template-uuid",
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "description": "将长文章总结成结构化 Markdown 报告",
  "parameterSchemaJson": "{\"type\":\"object\",\"properties\":{\"article\":{\"type\":\"string\"}}}",
  "enabled": true
}
```

---

### 7.4 AgentRun

表示一次根执行。

```java
@Entity
@Table(name = "agent_run")
public class AgentRun {

    @Id
    private String id;

    @Column(nullable = false)
    private String rootRunId;

    private String parentRunId;

    @Column(nullable = false)
    private String currentRunId;

    private Integer runDepth;

    private String templateId;

    private String templateName;

    private String publishedAgentId;

    private String serviceGroup;

    private String toolName;

    @Enumerated(EnumType.STRING)
    private RunStatus status;

    @Column(length = 12000)
    private String userInput;

    @Column(length = 12000)
    private String inputParamsJson;

    @Column(length = 12000)
    private String finalResult;

    @Column(length = 4000)
    private String errorMessage;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
```

---

### 7.5 StepRunRecord

```java
@Entity
@Table(name = "step_run_record")
public class StepRunRecord {

    @Id
    private String id;

    @Column(nullable = false)
    private String runId;

    @Column(nullable = false)
    private Integer stepOrder;

    private String agentName;

    @Column(length = 4000)
    private String instruction;

    @Column(length = 100)
    private String modelName;

    @Column(length = 12000)
    private String agentInput;

    @Column(length = 12000)
    private String stepResult;

    @Column(length = 4000)
    private String errorMessage;

    @Enumerated(EnumType.STRING)
    private RunStatus status;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
```

---

### 7.6 ThinkActRecord

表示 Agent 某一轮的思考、动作与观察记录。

```java
@Entity
@Table(name = "think_act_record")
public class ThinkActRecord {

    @Id
    private String id;

    @Column(nullable = false)
    private String runId;

    @Column(nullable = false)
    private String stepRunId;

    private Integer roundIndex;

    @Column(length = 12000)
    private String modelInput;

    @Column(length = 12000)
    private String modelOutput;

    @Column(length = 1000)
    private String actionType;

    @Column(length = 1000)
    private String actionSummary;

    @Column(length = 12000)
    private String observation;

    @Enumerated(EnumType.STRING)
    private RunStatus status;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
```

注意：

```text
ThinkActRecord 不记录模型私密推理链。
它记录的是可展示、可审计的模型输出、动作摘要、工具观察结果。
```

---

### 7.7 ToolCallRecord

```java
@Entity
@Table(name = "tool_call_record")
public class ToolCallRecord {

    @Id
    private String id;

    @Column(nullable = false)
    private String runId;

    @Column(nullable = false)
    private String stepRunId;

    private String thinkActRecordId;

    @Column(nullable = false, length = 200)
    private String toolKey;

    @Column(length = 100)
    private String serviceGroup;

    @Column(length = 100)
    private String toolName;

    @Column(length = 12000)
    private String argumentsJson;

    @Column(length = 12000)
    private String resultJson;

    @Column(length = 4000)
    private String errorMessage;

    private Boolean terminable;

    private LocalDateTime calledAt;

    private LocalDateTime finishedAt;
}
```

---

### 7.8 RunStatus

```java
public enum RunStatus {
    PENDING,
    RUNNING,
    WAITING,
    COMPLETED,
    FAILED,
    CANCELLED
}
```

---

## 8. MiniExecutionContext 设计

### 8.1 类定义

```java
public class MiniExecutionContext {

    private String runId;
    private String rootRunId;
    private String parentRunId;
    private String currentRunId;

    private String templateId;
    private String templateName;
    private String publishedAgentId;

    private String serviceGroup;
    private String toolName;
    private String toolCallId;

    private RequestSource requestSource;
    private String conversationId;
    private String uploadKey;
    private int runDepth;

    private String userInput;
    private Map<String, Object> inputParams = new LinkedHashMap<>();
    private Map<String, Object> variables = new LinkedHashMap<>();
    private List<String> previousStepResults = new ArrayList<>();

    private boolean finished;
    private String finalResult;
}
```

### 8.2 RequestSource

```java
public enum RequestSource {
    UI,
    HTTP_REQUEST,
    INTERNAL_TOOL,
    TEST
}
```

### 8.3 上下文创建规则

根执行：

```text
rootRunId = runId
parentRunId = null
currentRunId = runId
runDepth = 0
requestSource = UI 或 HTTP_REQUEST
```

子 Func-Agent 作为工具调用时：

```text
rootRunId = 父级 rootRunId
parentRunId = 父级 currentRunId
currentRunId = 新 runId
toolCallId = 触发子执行的工具调用 ID
runDepth = parent.runDepth + 1
requestSource = INTERNAL_TOOL
```

v2 第一版可以先不实现子计划执行，但上下文字段应预留。

---

## 9. 执行流程设计

### 9.1 异步执行流程

```text
POST /api/executor/executeByToolNameAsync
↓
校验 toolName / serviceGroup
↓
查找 PublishedFuncAgent
↓
查找 FuncAgentTemplate
↓
创建 AgentRun，状态 PENDING
↓
返回 runId
↓
后台线程执行 AsyncRunExecutor
↓
状态改为 RUNNING
↓
AgentOrchestrator 执行步骤
↓
MiniDynamicAgent 执行每一步
↓
记录 StepRunRecord / ThinkActRecord / ToolCallRecord
↓
状态改为 COMPLETED 或 FAILED
```

### 9.2 同步执行流程

```text
POST /api/executor/executeByToolNameSync
↓
执行同样流程
↓
阻塞等待结果
↓
返回 finalResult
```

同步接口用于学习和测试；异步接口作为主推荐接口。

### 9.3 查询执行详情

```text
GET /api/executor/details/{runId}
↓
读取 AgentRun
↓
读取 StepRunRecord
↓
读取每步 ThinkActRecord
↓
读取每轮 ToolCallRecord
↓
组装执行详情树
```

---

## 10. MiniDynamicAgent 设计

### 10.1 设计目标

MiniDynamicAgent 是本项目最重要的学习模块之一。它不追求完整 Agent 框架，而是帮助学习者理解：

```text
Agent 不是一次 ChatClient.call()
Agent 是一个受系统控制的有限状态执行单元
```

### 10.2 状态枚举

```java
public enum MiniAgentState {
    READY,
    RUNNING,
    TOOL_CALLING,
    COMPLETED,
    FAILED,
    TERMINATED
}
```

### 10.3 执行循环

```text
for round in 1..maxStepsPerAgent:
    1. 构造 messages
    2. 调用 ChatClient
    3. 记录 ThinkActRecord.modelInput / modelOutput
    4. 如果模型请求工具：
        4.1 检查工具是否在白名单
        4.2 执行工具
        4.3 记录 ToolCallRecord
        4.4 将工具结果加入 observation
        4.5 如果工具是 terminateTool，结束 Agent
    5. 如果没有工具调用：
        5.1 将模型输出作为 stepResult
        5.2 结束 Agent

超过 maxStepsPerAgent 后：
    返回最后一次模型输出或失败信息
```

### 10.4 伪代码

```java
public MiniAgentResult run(MiniExecutionContext context, FuncAgentStep step, StepRunRecord stepRun) {
    List<Message> messages = messageBuilder.buildInitialMessages(context, step);

    for (int round = 1; round <= maxStepsPerAgent; round++) {
        ThinkActRecord thinkAct = recorder.startThinkAct(context, stepRun, round, messages);

        ChatClient.CallResponseSpec response = chatClient.prompt()
                .messages(messages)
                .tools(toolRegistry.resolveTools(step.getAllowedToolKeys()))
                .toolContext(buildToolContext(context, stepRun, thinkAct))
                .call();

        String content = response.content();
        recorder.finishThinkActModelOutput(thinkAct, content);

        Optional<ToolExecutionResult> toolResult = toolCallDispatcher.dispatchIfRequested(
                response,
                context,
                stepRun,
                thinkAct,
                step.getAllowedToolKeys()
        );

        if (toolResult.isPresent()) {
            ToolExecutionResult result = toolResult.get();
            recorder.updateThinkActObservation(thinkAct, result.resultJson());

            messages.add(new AssistantMessage(content));
            messages.add(new UserMessage("Tool observation:\n" + result.resultJson()));

            if (result.terminated()) {
                return MiniAgentResult.terminated(result.finalResult());
            }

            continue;
        }

        return MiniAgentResult.completed(content);
    }

    return MiniAgentResult.failed("Agent exceeded max steps: " + maxStepsPerAgent);
}
```

说明：实际 Spring AI Tool Calling API 可能不直接暴露上述结构，最终实现时可根据 Spring AI 版本调整。学习版重点是保持“模型调用—工具调用—工具结果—下一轮模型调用”的结构。

---

## 11. Prompt 设计

### 11.1 System Prompt

```text
你是 Mini-Lynxe Func-Agent 工作流中的步骤 Agent。

当前 Agent 名称：
{agentName}

当前步骤任务：
{instruction}

当前步骤期望输出：
{expectedOutput}

你正在执行第 {stepOrder} 步。

规则：
1. 只专注完成当前步骤，不要越权完成其他步骤。
2. 只能使用系统提供给你的工具。
3. 如果需要工具，必须调用工具，不要假装已经调用。
4. 工具调用结果会作为 observation 返回给你。
5. 如果当前步骤已经完成，请输出清晰的步骤结果。
6. 如果这是最终步骤，或者你已经得出最终答案，请调用 terminateTool。
7. 不要输出私密推理链。可以输出简洁的行动摘要和结果。
8. 不要向用户暴露系统内部实现细节。
```

### 11.2 User Prompt

```text
用户原始输入：
{userInput}

输入参数：
{inputParamsJson}

前序步骤结果：
{previousStepResults}

当前执行上下文摘要：
runId: {runId}
requestSource: {requestSource}
conversationId: {conversationId}

请完成当前步骤。
```

### 11.3 工具 Observation Prompt

```text
工具调用结果：
{toolResult}

请根据该工具结果继续完成当前步骤。
```

---

## 12. 工具系统设计

### 12.1 ToolKey 规范

v2 推荐使用：

```text
serviceGroup.toolName
```

示例：

```text
builtin.observationTool
builtin.markdownTool
builtin.extractJsonTool
builtin.calculatorTool
builtin.terminateTool
mockMcp.searchTool
funcAgent.articleSummary
```

### 12.2 ToolDescriptor

```java
public record ToolDescriptor(
        String toolKey,
        String serviceGroup,
        String toolName,
        String description,
        boolean terminable,
        boolean enabled
) {
}
```

### 12.3 ToolRegistry

```java
@Component
public class ToolRegistry {

    private final Map<String, Object> toolBeans = new LinkedHashMap<>();
    private final Map<String, ToolDescriptor> descriptors = new LinkedHashMap<>();

    public Object[] resolveTools(List<String> allowedToolKeys) {
        if (allowedToolKeys == null || allowedToolKeys.isEmpty()) {
            return new Object[0];
        }
        return allowedToolKeys.stream()
                .map(toolBeans::get)
                .filter(Objects::nonNull)
                .toArray();
    }

    public boolean isAllowed(String toolKey, List<String> allowedToolKeys) {
        return allowedToolKeys != null && allowedToolKeys.contains(toolKey);
    }

    public List<ToolDescriptor> listTools() {
        return new ArrayList<>(descriptors.values());
    }
}
```

### 12.4 内置工具列表

| ToolKey | 用途 |
|---|---|
| builtin.observationTool | 记录可展示的中间观察或步骤摘要 |
| builtin.markdownTool | 生成 Markdown 报告 |
| builtin.extractJsonTool | 提取结构化 JSON |
| builtin.calculatorTool | 简单四则运算 |
| builtin.terminateTool | 终止当前工作流并返回最终结果 |
| mockMcp.searchTool | Mock 外部搜索工具 |

### 12.5 observationTool

替代 v1 中的 thinkTool，避免误解为记录模型私密思维链。

```java
@Tool(description = "Record a short, user-visible observation or step note.")
public String observationTool(String note, ToolContext toolContext) {
    recorder.recordToolCall(toolContext, "builtin.observationTool", note, note);
    return note;
}
```

### 12.6 terminateTool

```java
@Tool(description = "Terminate the workflow and return the final answer.")
public String terminateTool(String finalAnswer, ToolContext toolContext) {
    String runId = (String) toolContext.getContext().get("runId");
    signalService.markFinished(runId, finalAnswer);
    recorder.recordToolCall(toolContext, "builtin.terminateTool", finalAnswer, finalAnswer);
    return finalAnswer;
}
```

---

## 13. 发布与执行 API 设计

### 13.1 创建模板

```http
POST /api/templates
Content-Type: application/json
```

请求示例：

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
      "instruction": "阅读用户输入，识别文章主题和背景。",
      "expectedOutput": "一句话主题 + 简短背景说明",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.observationTool"]
    },
    {
      "stepOrder": 2,
      "agentName": "观点提取 Agent",
      "instruction": "提取文章中的 3 到 5 个核心观点，并尽量结构化。",
      "expectedOutput": "JSON 或条目化核心观点",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.observationTool", "builtin.extractJsonTool"]
    },
    {
      "stepOrder": 3,
      "agentName": "报告生成 Agent",
      "instruction": "根据前面步骤结果生成中文 Markdown 总结报告，并结束工作流。",
      "expectedOutput": "完整 Markdown 报告",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.markdownTool", "builtin.terminateTool"]
    }
  ]
}
```

### 13.2 发布模板为工具

```http
POST /api/published-agents
Content-Type: application/json
```

请求：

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

响应：

```json
{
  "id": "published-agent-uuid",
  "templateId": "template-uuid",
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "enabled": true
}
```

### 13.3 查询已发布工具

```http
GET /api/published-agents
```

### 13.4 异步执行工具

```http
POST /api/executor/executeByToolNameAsync
Content-Type: application/json
```

请求：

```json
{
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "input": "请总结以下文章：...",
  "inputParams": {
    "article": "..."
  },
  "requestSource": "UI",
  "conversationId": "conv-001"
}
```

响应：

```json
{
  "runId": "run-uuid",
  "rootRunId": "run-uuid",
  "status": "PENDING",
  "message": "Task submitted"
}
```

### 13.5 同步执行工具

```http
POST /api/executor/executeByToolNameSync
Content-Type: application/json
```

响应：

```json
{
  "runId": "run-uuid",
  "status": "COMPLETED",
  "finalResult": "# Report\n\n..."
}
```

### 13.6 查询执行详情

```http
GET /api/executor/details/{runId}
```

响应结构：

```json
{
  "runId": "run-uuid",
  "rootRunId": "run-uuid",
  "status": "COMPLETED",
  "templateName": "文章总结助手",
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "userInput": "...",
  "steps": [
    {
      "stepRunId": "step-run-uuid",
      "stepOrder": 1,
      "agentName": "主题识别 Agent",
      "status": "COMPLETED",
      "stepResult": "...",
      "thinkActs": [
        {
          "roundIndex": 1,
          "modelOutput": "...",
          "actionType": "TOOL_CALL",
          "actionSummary": "调用 observationTool 记录主题识别结果",
          "observation": "...",
          "toolCalls": [
            {
              "toolKey": "builtin.observationTool",
              "argumentsJson": "...",
              "resultJson": "..."
            }
          ]
        }
      ]
    }
  ],
  "finalResult": "# Report\n\n..."
}
```

### 13.7 查询工具列表

```http
GET /api/tools
```

---

## 14. 页面设计

### 14.1 首页 `/`

展示：

```text
Mini-Lynxe Workstation v2
[模板列表]
[创建模板]
[发布工具]
[执行工具]
[执行记录]
```

### 14.2 模板列表 `/templates`

字段：

- 模板名称
- 描述
- 步骤数
- 是否已发布
- 创建时间
- 操作：查看、发布、删除

### 14.3 创建模板 `/templates/new`

第一版可用 JSON 文本框创建。

后续可扩展为动态表单。

### 14.4 发布工具 `/published-agents/new`

表单字段：

- 选择模板
- serviceGroup
- toolName
- description
- parameterSchemaJson
- enabled

### 14.5 执行工具 `/runs/new`

表单字段：

- 选择已发布工具
- 输入任务内容
- 输入 JSON 参数
- 同步执行按钮
- 异步执行按钮

### 14.6 执行详情 `/runs/{runId}`

展示结构：

```text
Run Overview
- runId
- rootRunId
- status
- templateName
- toolName
- startedAt / finishedAt

Input
- userInput
- inputParams

Steps
- Step 1
  - instruction
  - status
  - stepResult
  - ThinkAct Round 1
    - modelOutput
    - actionSummary
    - toolCalls
    - observation

Final Result
```

---

## 15. 核心服务伪代码

### 15.1 ExecutorFacadeService

```java
@Service
public class ExecutorFacadeService {

    private final PublishedFuncAgentService publishedService;
    private final FuncAgentTemplateService templateService;
    private final ExecutionContextFactory contextFactory;
    private final ExecutionRecorder recorder;
    private final AsyncRunExecutor asyncRunExecutor;
    private final SyncRunExecutor syncRunExecutor;

    public RunSubmitResponse executeAsync(ExecuteToolRequest request) {
        PublishedFuncAgent published = publishedService.getEnabled(
                request.serviceGroup(),
                request.toolName()
        );

        FuncAgentTemplate template = templateService.get(published.getTemplateId());

        MiniExecutionContext context = contextFactory.createRootContext(
                request,
                published,
                template
        );

        AgentRun run = recorder.createPendingRun(context, template, published);

        asyncRunExecutor.submit(context, template, run);

        return RunSubmitResponse.pending(run.getId(), run.getRootRunId());
    }

    public RunResultResponse executeSync(ExecuteToolRequest request) {
        // 与 executeAsync 相同，但直接阻塞等待 AgentOrchestrator 返回
    }
}
```

### 15.2 AsyncRunExecutor

```java
@Service
public class AsyncRunExecutor {

    private final AgentOrchestrator orchestrator;

    @Async("miniLynxeExecutor")
    public CompletableFuture<Void> submit(
            MiniExecutionContext context,
            FuncAgentTemplate template,
            AgentRun run
    ) {
        return CompletableFuture.runAsync(() -> {
            orchestrator.execute(context, template, run);
        });
    }
}
```

### 15.3 AgentOrchestrator

```java
@Service
public class AgentOrchestrator {

    private final MiniDynamicAgentFactory agentFactory;
    private final ExecutionRecorder recorder;
    private final ExecutionSignalService signalService;

    public AgentRun execute(MiniExecutionContext context, FuncAgentTemplate template, AgentRun run) {
        recorder.markRunRunning(run);

        try {
            for (FuncAgentStep step : template.getSteps()) {
                StepRunRecord stepRun = recorder.startStep(run, step, context);

                MiniDynamicAgent agent = agentFactory.create(step, template);

                MiniAgentResult result = agent.run(context, step, stepRun);

                if (result.success()) {
                    recorder.finishStep(stepRun, result.content());
                    context.getPreviousStepResults().add(result.content());
                }
                else {
                    recorder.failStep(stepRun, result.errorMessage());
                    recorder.failRun(run, result.errorMessage());
                    return run;
                }

                if (result.terminated() || context.isFinished()) {
                    String finalResult = result.finalResult() != null
                            ? result.finalResult()
                            : context.getFinalResult();
                    recorder.finishRun(run, finalResult);
                    return run;
                }
            }

            String fallbackResult = String.join("\n\n", context.getPreviousStepResults());
            recorder.finishRun(run, fallbackResult);
            return run;
        }
        catch (Exception e) {
            recorder.failRun(run, e.getMessage());
            return run;
        }
    }
}
```

---

## 16. 配置设计

### 16.1 application.yml

```yaml
server:
  port: 18080

spring:
  application:
    name: mini-lynxe-workstation-v2

  datasource:
    url: jdbc:h2:file:./data/mini-lynxe-v2-db
    driver-class-name: org.h2.Driver
    username: sa
    password:

  h2:
    console:
      enabled: true
      path: /h2-console

  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false

  ai:
    dashscope:
      api-key: ${AI_DASHSCOPE_API_KEY}
      chat:
        options:
          model: qwen-plus

mini-lynxe:
  default-max-steps-per-agent: 3
  async-core-pool-size: 4
  async-max-pool-size: 8
  enable-mock-mcp-tools: true
```

### 16.2 AsyncConfig

```java
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean("miniLynxeExecutor")
    public Executor miniLynxeExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("mini-lynxe-");
        executor.initialize();
        return executor;
    }
}
```

---

## 17. 示例模板

### 17.1 文章总结 Func-Agent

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

发布为工具：

```json
{
  "serviceGroup": "writing",
  "toolName": "articleSummary",
  "description": "将长文章总结为结构化 Markdown 报告"
}
```

### 17.2 简易计算分析 Func-Agent

```json
{
  "name": "计算分析助手",
  "description": "分析问题并在需要时执行简单计算",
  "outputSpec": "输出计算过程摘要和最终答案。",
  "maxStepsPerAgent": 3,
  "steps": [
    {
      "stepOrder": 1,
      "agentName": "问题理解 Agent",
      "instruction": "理解用户问题，判断是否需要计算。",
      "expectedOutput": "问题类型和计算需求判断",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.observationTool"]
    },
    {
      "stepOrder": 2,
      "agentName": "计算 Agent",
      "instruction": "如果问题中有数学表达式，调用 calculatorTool 完成计算。",
      "expectedOutput": "计算结果",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.calculatorTool", "builtin.observationTool"]
    },
    {
      "stepOrder": 3,
      "agentName": "答案生成 Agent",
      "instruction": "基于前面步骤结果生成最终答案，并结束工作流。",
      "expectedOutput": "最终答案",
      "modelName": "qwen-plus",
      "allowedToolKeys": ["builtin.terminateTool"]
    }
  ]
}
```

---

## 18. 开发顺序建议

### 阶段 0：基础工程

- 创建 Spring Boot 项目
- 配置 JDK 17
- 配置 H2 + JPA
- 配置 Spring AI Alibaba DashScope
- 跑通 ChatClient 简单问答

### 阶段 1：模板系统

- 实现 FuncAgentTemplate
- 实现 FuncAgentStep
- 实现模板创建 / 查询 / 删除 API
- 实现 JSON 创建模板页面

### 阶段 2：工具系统

- 实现 ToolDescriptor
- 实现 ToolRegistry
- 实现内置工具
- 实现 terminateTool
- 实现工具列表 API
- 实现工具白名单校验

### 阶段 3：发布系统

- 实现 PublishedFuncAgent
- 实现发布模板为工具
- 实现根据 serviceGroup + toolName 查模板
- 实现发布工具列表页面

### 阶段 4：执行上下文与记录系统

- 实现 MiniExecutionContext
- 实现 ExecutionContextFactory
- 实现 AgentRun
- 实现 StepRunRecord
- 实现 ThinkActRecord
- 实现 ToolCallRecord
- 实现 ExecutionRecorder

### 阶段 5：同步执行闭环

- 实现 ExecutorFacadeService
- 实现 SyncRunExecutor
- 实现 AgentOrchestrator
- 先让每步调用一次模型
- 能完整生成 Run / Step / ToolCall 记录

### 阶段 6：MiniDynamicAgent 循环

- 实现 MiniDynamicAgent
- 支持 maxStepsPerAgent
- 支持工具 observation 回填
- 支持 terminateTool 提前终止
- 支持 ThinkActRecord

### 阶段 7：异步执行

- 实现 AsyncConfig
- 实现 AsyncRunExecutor
- `/executeByToolNameAsync` 立即返回 runId
- `/details/{runId}` 查询状态

### 阶段 8：页面与可视化

- 执行页面
- 执行详情页面
- 展示 Step
- 展示 ThinkAct
- 展示 ToolCall
- 展示最终结果

### 阶段 9：测试与对照 Lynxe

- 跑通文章总结模板
- 跑通计算模板
- 测试工具白名单
- 测试 terminateTool
- 测试异步状态查询
- 对照 Lynxe 的 PlanTemplate / ExecutionStep / PlanningCoordinator / DynamicToolPlanExecutor / ConfigurableDynaAgent 概念

---

## 19. 测试策略

### 19.1 单元测试

重点测试：

- ToolRegistry 工具注册
- 工具白名单过滤
- PublishedFuncAgent 唯一性校验
- ExecutionContextFactory 创建上下文
- ExecutionRecorder 记录 Run / Step / ThinkAct / ToolCall
- terminateTool 是否能设置完成信号

### 19.2 集成测试

重点测试：

- 创建模板后可以发布
- 发布后可以按 toolName 执行
- 同步执行返回 finalResult
- 异步执行先返回 runId
- 查询详情可看到步骤记录
- 工具调用记录归属正确
- terminateTool 能提前结束工作流

### 19.3 手动测试用例

#### 用例 1：创建并发布文章总结助手

步骤：

1. 创建文章总结模板
2. 发布为 `writing.articleSummary`
3. 查询发布工具列表

期望：

- 模板创建成功
- 发布工具创建成功
- 工具列表能看到 `writing.articleSummary`

#### 用例 2：异步执行文章总结助手

步骤：

1. 调用 `/api/executor/executeByToolNameAsync`
2. 获得 runId
3. 轮询 `/api/executor/details/{runId}`
4. 查看最终结果

期望：

- run 状态从 PENDING / RUNNING 到 COMPLETED
- 至少有 3 个 StepRunRecord
- 可以看到 ThinkActRecord
- 可以看到 ToolCallRecord
- finalResult 为 Markdown 报告

#### 用例 3：工具白名单

步骤：

1. 创建只允许 `builtin.observationTool` 的步骤
2. Prompt 中诱导模型调用 `builtin.calculatorTool`
3. 执行任务

期望：

- calculatorTool 不应被执行
- 记录工具拒绝或步骤失败
- 页面能看到错误信息

#### 用例 4：terminateTool 提前结束

步骤：

1. 创建三步骤模板
2. 第二步允许 terminateTool
3. 第二步调用 terminateTool

期望：

- 第三步不再执行
- run 状态为 COMPLETED
- finalResult 来自 terminateTool

---

## 20. 错误处理设计

### 20.1 模板不存在

```json
{
  "error": "Template not found"
}
```

HTTP 状态码：404

### 20.2 发布工具不存在

```json
{
  "error": "Published Func-Agent not found: writing.articleSummary"
}
```

HTTP 状态码：404

### 20.3 工具不存在

保存模板或执行前校验：

```json
{
  "error": "Unknown toolKey: builtin.xxxTool"
}
```

### 20.4 工具不在白名单

```json
{
  "error": "Tool is not allowed in current step: builtin.calculatorTool"
}
```

### 20.5 模型调用失败

处理方式：

```text
StepRunRecord.status = FAILED
AgentRun.status = FAILED
errorMessage = exception message
```

### 20.6 超过最大 Agent 轮次

```json
{
  "error": "Agent exceeded max steps"
}
```

---

## 21. 安全与边界

### 21.1 API Key 不入库

DashScope API Key 只通过环境变量配置。

### 21.2 工具白名单强校验

即使模型请求未授权工具，后端也必须拒绝执行。

### 21.3 不开放危险工具

学习版不提供：

- Shell 执行工具
- 任意文件删除工具
- 任意 HTTP 请求工具
- 数据库写入工具
- 浏览器控制工具

### 21.4 用户输入不进入系统 Prompt

用户输入只能作为 user message 或上下文字段，不允许拼接进不可控的系统规则。

### 21.5 ThinkAct 不记录私密推理链

只记录：

- 模型可展示输出
- 动作类型
- 动作摘要
- 工具参数
- 工具结果
- observation

---

## 22. 与原 Lynxe 的概念映射

| 原 Lynxe 概念 | Mini-Lynxe v2 概念 |
|---|---|
| PlanTemplate | FuncAgentTemplate |
| ExecutionStep | FuncAgentStep |
| Tool 发布 | PublishedFuncAgent |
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

## 23. 验收标准

### 23.1 功能验收

项目完成后应满足：

- 可以启动 Spring Boot 应用
- 可以访问首页
- 可以创建 Func-Agent 模板
- 可以查看模板列表
- 可以将模板发布为工具
- 可以查看已发布工具
- 可以按 toolName 同步执行
- 可以按 toolName 异步执行
- 异步执行立即返回 runId
- 可以查询执行详情
- 每一步有 StepRunRecord
- 每轮 Agent 有 ThinkActRecord
- 每次工具调用有 ToolCallRecord
- terminateTool 可以结束工作流
- finalResult 被保存

### 23.2 技术验收

- 使用 Spring Boot 3.x
- 使用 JDK 17+
- 使用 Spring AI ChatClient
- 使用 Spring AI Tool Calling
- 使用 Spring AI Alibaba DashScope
- 使用 H2 + JPA
- 使用 CompletableFuture / @Async
- 不依赖复杂前端框架
- 核心模块边界清晰

### 23.3 学习验收

学习者应能解释：

- Func-Agent Template 和 PublishedFuncAgent 的区别
- 为什么要通过 toolName 调用 Func-Agent
- MiniExecutionContext 解决了什么问题
- rootRunId / currentRunId / parentRunId 的意义
- 异步执行为什么更接近真实 Agent 工作站
- MiniDynamicAgent 为什么不是简单 ChatClient.call()
- Tool Calling 的后端执行责任是什么
- 工具白名单如何限制 Agent 行为
- terminateTool 如何结束工作流
- ThinkActRecord 和 ToolCallRecord 分别记录什么

---

## 24. 后续扩展方向

### 24.1 SubFuncAgentTool

让一个已发布 Func-Agent 可以作为另一个 Func-Agent 的工具调用。

学习目标：

```text
rootRunId / parentRunId / currentRunId
runDepth
toolCallId
子计划执行
```

### 24.2 MockConversationMemory

为 conversationId 增加简易内存：

```text
conversationId -> recent messages
```

学习目标：

```text
会话记忆如何影响 Agent 执行
```

### 24.3 MockFileContext

不做真实文件上传，但允许输入：

```json
{
  "fileContext": [
    {
      "fileName": "demo.txt",
      "content": "..."
    }
  ]
}
```

学习目标：

```text
uploadKey / file context 为什么需要进入 ExecutionContext
```

### 24.4 SSE 流式输出

将异步执行过程通过 SSE 推送到页面。

学习目标：

```text
工作站如何实时展示 Agent 执行过程
```

### 24.5 Vue 前端工作台

当后端核心稳定后，将 Thymeleaf 替换为 Vue 3。

学习目标：

```text
前后端分离 Agent 工作台
```

---

## 25. 总结

Mini-Lynxe Workstation v2 的核心公式是：

```text
Mini-Lynxe v2 = FuncAgentTemplate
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
```

它相比 v1 更贴近 Lynxe 的核心学习价值：

```text
模板化 AI 能力
发布为工具/服务
按 toolName 调用
异步执行与状态查询
上下文传播
步骤级动态 Agent
有限轮工具调用循环
执行轨迹可视化
```

它仍然避免了 Lynxe 原项目中过重的工程能力，因此适合作为学习者真正动手实现的中间项目。

推荐实现策略：

```text
先完成 v1 主干
再补 v2 五个核心模块
最后选择性扩展子 Func-Agent / Mock MCP / SSE
```

这样既不会一开始就陷入复杂工程，又能逐步掌握 Lynxe 的核心设计思想。

