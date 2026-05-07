# API 示例

以下示例假设应用运行在：

```text
http://localhost:18080
```

启动应用或运行真实 Agent 测试前，需要配置 DashScope API Key：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
```

如果要初始化内置示例 Agent：

```powershell
$env:AGENT_WORKSTATION_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

示例数据会幂等发布：

- `math.calcAnalysis`
- `writing.articleSummary`
- `demo.parentCalcReporter`

## 创建带工具约束的模板

```powershell
$BASE="http://localhost:18080"

$template = curl.exe -s -X POST "$BASE/api/templates" `
  -H "Content-Type: application/json" `
  -d '{
    "name": "API 示例计算 Agent",
    "description": "一个要求调用 calculatorTool 和 terminateTool 的真实计算流程。",
    "outputSpec": "最终答案必须来自 terminateTool。",
    "maxStepsPerAgent": 2,
    "steps": [
      {
        "stepOrder": 1,
        "agentName": "计算 Agent",
        "instruction": "你必须使用 inputParams.expression 中的算式调用 calculatorTool，并通过原生工具调用完成计算。",
        "modelName": "qwen-plus",
        "expectedOutput": "计算器返回的精确结果。",
        "allowedToolKeys": ["builtin.calculatorTool"],
        "requiredToolKeys": ["builtin.calculatorTool"],
        "toolChoicePolicy": "REQUIRED_ALL"
      },
      {
        "stepOrder": 2,
        "agentName": "最终回答 Agent",
        "instruction": "你必须调用 terminateTool，并把完整最终答案放入 finalAnswer。",
        "modelName": "qwen-plus",
        "expectedOutput": "最终答案。",
        "allowedToolKeys": ["builtin.terminateTool"],
        "requiredToolKeys": ["builtin.terminateTool"],
        "toolChoicePolicy": "TERMINATE_REQUIRED"
      }
    ]
  }' | ConvertFrom-Json

$template.id
```

## 发布模板为工具

```powershell
$published = curl.exe -s -X POST "$BASE/api/published-agents" `
  -H "Content-Type: application/json" `
  -d "{
    `"templateId`": `"$($template.id)`",
    `"toolName`": `"apiCalc`",
    `"serviceGroup`": `"demo`",
    `"description`": `"API 示例计算 Agent`",
    `"parameterSchemaJson`": `"{\`"type\`":\`"object\`",\`"properties\`":{\`"input\`":{\`"type\`":\`"string\`"},\`"inputParams\`":{\`"type\`":\`"object\`"}}}`",
    `"enabled`": true
  }" | ConvertFrom-Json

$published.id
```

发布后可以通过下面的工具名调用：

```text
demo.apiCalc
```

## 同步执行发布工具

```powershell
$apiCalcResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "demo",
    "toolName": "apiCalc",
    "input": "请精确计算 18 / 3 + 4。",
    "inputParams": {
      "expression": "18 / 3 + 4"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$apiCalcResult
```

## 异步执行发布工具

```powershell
$submit = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameAsync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "请精确计算 9 * 9。",
    "inputParams": {
      "expression": "9 * 9"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$submit.runId
```

## 查询工具和发布列表

```powershell
curl.exe -s "$BASE/api/tools"
curl.exe -s "$BASE/api/published-agents"
```

## 执行 math.calcAnalysis

`math.calcAnalysis` 是示例 Func-Agent。它的计算步骤要求：

- `allowedToolKeys`: `["builtin.calculatorTool"]`
- `requiredToolKeys`: `["builtin.calculatorTool"]`
- `toolChoicePolicy`: `REQUIRED_ALL`

```powershell
$syncResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "请精确计算 (12 + 8) * 3 / 5，并简要解释结果。",
    "inputParams": {
      "expression": "(12 + 8) * 3 / 5"
    },
    "requestSource": "TEST",
    "conversationId": "api-demo-math",
    "uploadKey": "api-demo-upload"
  }' | ConvertFrom-Json

$syncResult
```

## 执行 writing.articleSummary

```powershell
$summaryResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "writing",
    "toolName": "articleSummary",
    "input": "AgentWorkStation 使用模板、发布工具、Graph 执行、模型轮次和工具调用记录，构建可扩展的 Func-Agent 工作站。",
    "inputParams": {
      "language": "zh"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$summaryResult
```

## 执行 demo.parentCalcReporter

`demo.parentCalcReporter` 会通过 `builtin.callFuncAgentTool` 调用 `math.calcAnalysis`。详情响应中应能看到父 run 的 `builtin.callFuncAgentTool` 工具调用，以及 `childRuns` 中的子 run。

```powershell
$parentResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "demo",
    "toolName": "parentCalcReporter",
    "input": "请调用 math.calcAnalysis 精确计算 7 * (8 + 2)，然后汇报结果。",
    "inputParams": {
      "expression": "7 * (8 + 2)"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$parentResult
```

## 查询执行详情

```powershell
curl.exe -s "$BASE/api/executor/details/$($syncResult.runId)"
curl.exe -s "$BASE/api/executor/details/$($parentResult.runId)"
```

详情响应包含：

```text
run
invocationSnapshot
graphEvents
steps
modelTurns
toolCalls
childRuns
finalResult
errorMessage
```

## 错误响应

API 只返回结构化错误，不返回堆栈：

```json
{
  "error": "Bad Request",
  "message": "Tool policy not satisfied",
  "path": "/api/executor/executeByToolNameSync",
  "timestamp": "2026-05-06T12:00:00"
}
```
