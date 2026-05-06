# Mini-Lynxe Workstation v2

## 项目定位

Mini-Lynxe Workstation v2 是一个学习版 Java Func-Agent 工作站。它用一个较小的 Spring Boot 单体应用演示 Lynxe 类项目中的核心思想：Func-Agent 模板化、发布为可调用工具、按 `serviceGroup + toolName` 执行、执行上下文传播、有限轮 Agent 工具调用、执行轨迹持久化与页面查看。

本项目不是生产级 Agent 平台。它不实现多租户、权限系统、真实 MCP 网关、危险 Shell 工具、任意 HTTP 工具、复杂文件系统操作、分布式调度或生产级任务恢复。

## 技术栈

- Java 17+
- Maven
- Spring Boot 3.x
- Spring AI + Spring AI Alibaba DashScope
- Spring Web
- Spring Data JPA
- H2 Database
- Thymeleaf
- 原生 HTML / CSS / Fetch

## 环境要求

- JDK 17 或更高版本
- Maven 3.9 或更高版本
- 可选：DashScope API Key

没有 DashScope API Key 时，应用仍可启动。执行器会使用学习版 mock 回退结果，方便本地理解模板、执行记录和页面流程。

## 设置 AI_DASHSCOPE_API_KEY

PowerShell：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
```

cmd：

```bat
set AI_DASHSCOPE_API_KEY=your-dashscope-api-key
```

如果不设置该环境变量，应用不会连接真实大模型。

## 启动

默认端口是 `18080`：

```powershell
mvn spring-boot:run
```

访问首页：

```text
http://localhost:18080
```

常用页面：

```text
http://localhost:18080/templates
http://localhost:18080/published-agents
http://localhost:18080/runs/new
```

## 访问 H2

H2 Console：

```text
http://localhost:18080/h2-console
```

连接信息：

```text
JDBC URL: jdbc:h2:file:./data/mini-lynxe-v2-db
User Name: sa
Password:
```

测试环境使用内存 H2，不会写入 `data/`。

## 初始化示例数据

PowerShell：

```powershell
$env:MINI_LYNXE_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

也可以在配置中设置：

```yaml
mini-lynxe:
  init-sample-data: true
```

示例数据初始化是幂等的：如果同名模板或同名发布工具已存在，不会重复创建。

初始化后会得到两个示例：

- `文章总结助手`，发布工具：`writing.articleSummary`
- `计算分析助手`，发布工具：`math.calcAnalysis`

## 执行文章总结助手

先启动应用并初始化示例数据，然后打开：

```text
http://localhost:18080/runs/new
```

选择：

```text
serviceGroup: writing
toolName: articleSummary
```

输入示例：

```text
请总结这段文字：Mini-Lynxe 是一个学习版 Func-Agent 工作站，用模板、发布工具、执行上下文和执行记录来帮助理解 Agent 工程化。
```

也可以使用 API：

```powershell
curl.exe -X POST "http://localhost:18080/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "writing",
    "toolName": "articleSummary",
    "input": "请总结这段文字：Mini-Lynxe 是一个学习版 Func-Agent 工作站。",
    "inputParams": {
      "language": "zh-CN"
    },
    "requestSource": "TEST"
  }'
```

## 执行计算分析助手

页面方式：

```text
http://localhost:18080/runs/new
```

选择：

```text
serviceGroup: math
toolName: calcAnalysis
```

输入示例：

```text
请计算 (12 + 8) * 3 / 5，并说明计算过程。
```

API 方式：

```powershell
curl.exe -X POST "http://localhost:18080/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "请计算 (12 + 8) * 3 / 5，并说明计算过程。",
    "inputParams": {
      "expression": "(12 + 8) * 3 / 5"
    },
    "requestSource": "TEST"
  }'
```

## 常用 API

```text
GET    /api/templates
POST   /api/templates
GET    /api/templates/{id}
DELETE /api/templates/{id}

GET    /api/published-agents
POST   /api/published-agents
GET    /api/published-agents/{id}
PATCH  /api/published-agents/{id}/enabled
DELETE /api/published-agents/{id}

GET    /api/tools

POST   /api/executor/executeByToolNameSync
POST   /api/executor/executeByToolNameAsync
GET    /api/executor/details/{runId}
```

更多可复制请求见 [API_EXAMPLES.md](API_EXAMPLES.md)。

## 文档

- [DESIGN.md](DESIGN.md)：架构、模块、数据模型和 Lynxe 概念映射
- [API_EXAMPLES.md](API_EXAMPLES.md)：curl 请求示例
- [LEARNING_GUIDE.md](LEARNING_GUIDE.md)：推荐学习顺序
- [minilynxe_design.md](minilynxe_design.md)：原始设计与阶段规划文档
- [minilynxe_codex_knowledge.md](minilynxe_codex_knowledge.md)：给 Codex 的项目预知识
- [codex_prompt.md](codex_prompt.md)：按阶段开发 Prompt

## 测试

```powershell
mvn test
```

测试不调用真实大模型。大模型相关测试使用 FakeLlmClient 或无 API Key mock 回退。

## 常见问题

### 没有 DashScope API Key 能运行吗？

可以。没有 `AI_DASHSCOPE_API_KEY` 时，应用仍会启动，执行器使用 mock 回退结果。这样可以先学习模板、发布、执行记录和页面流程。

### 为什么真实模型不一定会调用工具？

本项目只实现学习版工具调用协议。真实模型需要按约定返回包含 `toolCall` 的 JSON，`RealSpringAiLlmClient` 才会解析为工具调用。它不是完整生产级 Tool Calling 编排器。

### 为什么没有危险 Shell、HTTP、文件工具？

这是学习项目，目标是理解 Func-Agent 工作站结构，不提供可能造成环境风险的通用执行工具。

### 示例数据重复初始化会重复创建吗？

不会。初始化逻辑会检查同名模板和同名发布工具。

### H2 文件数据库在哪里？

默认在：

```text
./data/mini-lynxe-v2-db
```

如果想重新开始，可以停止应用后处理该目录中的 H2 文件。
