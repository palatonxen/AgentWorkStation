# Mini-Lynxe Workstation v2

Mini-Lynxe is a Spring Boot Java Func-Agent workstation. The current refactor target is a real, extensible Agent system based on Spring AI Alibaba Agent Framework and Graph rather than a mock learning demo.

## Stack

- Java 17+
- Maven
- Spring Boot 3.x
- Spring AI + Spring AI Alibaba DashScope
- Spring AI Alibaba Agent Framework
- Spring AI Alibaba Graph Core
- Spring Web
- Spring Data JPA
- H2 Database
- Thymeleaf

## Required Environment

Starting with the `real-agent-runtime` refactor, a DashScope API key is required. The app fails fast when `mini-lynxe.llm.require-api-key=true` and no key is configured.

PowerShell:

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
```

cmd:

```bat
set AI_DASHSCOPE_API_KEY=your-dashscope-api-key
```

Missing `AI_DASHSCOPE_API_KEY` is not treated as a mock mode. Configure the key before starting the app or running tests that load the Spring context.

## Start

Default port: `18080`.

```powershell
mvn spring-boot:run
```

Open:

```text
http://localhost:18080
```

Common pages:

```text
http://localhost:18080/templates
http://localhost:18080/published-agents
http://localhost:18080/runs/new
```

## H2 Console

```text
http://localhost:18080/h2-console
```

Connection:

```text
JDBC URL: jdbc:h2:file:./data/mini-lynxe-v2-db
User Name: sa
Password:
```

Tests use an in-memory H2 database.

## Sample Data

PowerShell:

```powershell
$env:MINI_LYNXE_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

Or configure:

```yaml
mini-lynxe:
  init-sample-data: true
```

Sample initialization is idempotent.

When sample data is enabled, the app creates and publishes three real Func-Agent tools that run through DashScope and ToolCallback:

- `math.calcAnalysis`: understands a calculation request, must call `builtin.calculatorTool`, then terminates with `builtin.terminateTool`.
- `writing.articleSummary`: identifies topic, extracts claims, then terminates with a Markdown summary.
- `demo.parentCalcReporter`: must call `builtin.callFuncAgentTool` to invoke `math.calcAnalysis`, then terminates with a parent report.

Example sync call:

```powershell
curl.exe -s -X POST "http://localhost:18080/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "Calculate exactly (12 + 8) * 3 / 5 and explain the result briefly.",
    "inputParams": {
      "expression": "(12 + 8) * 3 / 5"
    },
    "requestSource": "TEST"
  }'
```

## API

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

More request examples are in [API_EXAMPLES.md](API_EXAMPLES.md).

## Tests

Set `AI_DASHSCOPE_API_KEY` before running the test suite:

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
mvn test
```

`mvn test` runs real Agent, LLM, Tool Calling, Graph, executor, terminate, policy, and parent-child Func-Agent integration tests by default. These tests call DashScope and consume real model API quota. Missing `AI_DASHSCOPE_API_KEY` is a test failure, not a skipped test.

Legacy fake LLM Agent tests are not part of the main test suite. Current Agent/runtime acceptance is covered by the `*IT` real integration tests.

## CI

GitHub Actions or any other CI runner must configure an `AI_DASHSCOPE_API_KEY` secret and expose it as an environment variable before running Maven:

```yaml
env:
  AI_DASHSCOPE_API_KEY: ${{ secrets.AI_DASHSCOPE_API_KEY }}

steps:
  - run: mvn test
```
