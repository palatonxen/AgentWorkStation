# AgentWorkStation

AgentWorkStation 是一个基于 Spring Boot 的 Java Agent 学习工作站。当前版本的主运行时已经切换为真实的 Spring AI Alibaba Agent Framework / Graph Runtime，并通过 DashScope 真实模型与 Spring AI 原生 `ToolCallback` 完成工具调用。

本项目不再以内置 mock LLM 或文本 JSON 工具协议作为主路径。所有 Agent 验收都围绕真实模型调用、真实工具调用记录、Graph 执行轨迹和父子 Agent 运行链路展开。

## 技术栈

- Java 17+
- Maven
- Spring Boot 3.x
- Spring AI
- Spring AI Alibaba DashScope
- Spring AI Alibaba Agent Framework
- Spring AI Alibaba Graph Core
- Spring Web
- Spring Data JPA
- H2 Database
- Thymeleaf

## 必需环境变量

应用和加载 Spring 上下文的 Agent 测试都需要配置 DashScope API Key：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
```

如果 `agent-workstation.llm.require-api-key=true` 且没有配置 `AI_DASHSCOPE_API_KEY`，应用会 fail fast。缺少 API Key 不会自动切换到 mock 模式。

## 启动应用

默认端口为 `18080`：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
mvn spring-boot:run
```

启动后访问：

```text
http://localhost:18080
```

常用页面：

```text
http://localhost:18080/templates
http://localhost:18080/published-agents
http://localhost:18080/runs/new
```

## H2 控制台

```text
http://localhost:18080/h2-console
```

连接信息：

```text
JDBC URL: jdbc:h2:file:./data/agent-workstation-db
User Name: sa
Password:
```

测试环境使用内存 H2 数据库。

## 初始化示例数据

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
$env:AGENT_WORKSTATION_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

也可以在配置文件中启用：

```yaml
agent-workstation:
  init-sample-data: true
```

示例数据初始化是幂等的，会发布三个真实 Func-Agent：

- `math.calcAnalysis`：理解计算请求，必须调用 `builtin.calculatorTool`，最后通过 `builtin.terminateTool` 结束。
- `writing.articleSummary`：识别主题、提取要点，并输出 Markdown 摘要。
- `demo.parentCalcReporter`：调用 `builtin.callFuncAgentTool` 执行 `math.calcAnalysis`，形成父子 run 链路。

## 同步执行示例

```powershell
curl.exe -s -X POST "http://localhost:18080/api/executor/executeByToolNameSync" `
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

更多 API 请求示例见 [API_EXAMPLES.md](API_EXAMPLES.md)。

## API 概览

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

## 运行测试

完整测试会调用真实 DashScope 模型，请先设置 API Key：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
mvn test
```

`mvn test` 默认覆盖真实 Agent、LLM、Tool Calling、Graph、同步/异步执行、终止工具、策略校验和父子 Func-Agent 集成。缺少 `AI_DASHSCOPE_API_KEY` 是测试失败，不是跳过测试。

真实 API 调用会消耗 DashScope 调用额度，可能产生费用。验证非 LLM 逻辑时，优先运行更小范围的单元测试。

## 真实端到端验收

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
.\scripts\e2e_real_agent_smoke.ps1
```

脚本会启动应用、初始化示例数据、执行 `math.calcAnalysis` 并确认 `builtin.calculatorTool` 调用，再执行 `demo.parentCalcReporter` 并确认 child run。完整说明见 [docs/REAL_AGENT_ACCEPTANCE.md](docs/REAL_AGENT_ACCEPTANCE.md)。

## 安全边界

运行边界主要配置在 `agent-workstation.graph`、`agent-workstation.llm` 和 `agent-workstation.tools`：

- `max-total-model-calls`：单次 run 允许的最大模型调用次数。
- `max-total-tool-calls`：单次 run 允许的最大工具调用次数。
- `max-run-depth`：父子 Func-Agent 最大调用深度。
- `max-step-count`：单个模板最大步骤数。
- `max-tokens-per-run`：预留的 token 预算配置。
- `allowed-models`：step 级 `modelName` 的模型白名单。
- `denied-tool-keys`：任何 step 都不得暴露的工具 key。

Prompt 侧遵守两个原则：用户输入只进入 `UserMessage`，不会拼进 system rules；系统指令由模板 step instruction 构造，并与用户输入分离。项目不会要求模型输出隐藏推理链。

## 运行架构

唯一正式执行内核如下：

```text
ExecutorFacadeService
  -> RunSubmissionService
  -> GraphRunExecutor / GraphAsyncRunExecutor
  -> AgentWorkStationGraphCompiler
  -> StepAgentFactory
  -> Spring AI native ToolCallback / ToolCallingManager
```

旧版手写 Agent loop、Fake LLM、JSON toolCall 文本协议已删除。迁移原因见 [DESIGN.md](DESIGN.md) 的“迁移说明”。

## CI 配置

CI 运行 Maven 前必须注入 `AI_DASHSCOPE_API_KEY`：

```yaml
env:
  AI_DASHSCOPE_API_KEY: ${{ secrets.AI_DASHSCOPE_API_KEY }}

steps:
  - run: mvn test
```
