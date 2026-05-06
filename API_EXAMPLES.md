# API Examples

These examples assume the app is running at:

```text
http://localhost:18080
```

Use a real DashScope API key before starting the app or running tests:

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
```

To initialize the built-in real Agent examples:

```powershell
$env:MINI_LYNXE_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

Sample initialization is idempotent and publishes:

- `math.calcAnalysis`
- `writing.articleSummary`
- `demo.parentCalcReporter`

## Create A Tool-Constrained Template

```powershell
$BASE="http://localhost:18080"

$template = curl.exe -s -X POST "$BASE/api/templates" `
  -H "Content-Type: application/json" `
  -d '{
    "name": "API Example Calculator Agent",
    "description": "A real calculator workflow that requires calculatorTool and terminateTool.",
    "outputSpec": "Final answer from terminateTool.",
    "maxStepsPerAgent": 2,
    "steps": [
      {
        "stepOrder": 1,
        "agentName": "Calculation Agent",
        "instruction": "You must call calculatorTool with the arithmetic expression from inputParams.expression. Use a native tool call. Do not write a JSON toolCall in your message.",
        "modelName": "qwen-plus",
        "expectedOutput": "Calculator result.",
        "allowedToolKeys": ["builtin.calculatorTool"],
        "requiredToolKeys": ["builtin.calculatorTool"],
        "toolChoicePolicy": "REQUIRED_ALL"
      },
      {
        "stepOrder": 2,
        "agentName": "Final Answer Agent",
        "instruction": "You must call terminateTool with finalAnswer set to the complete final answer. Use a native tool call. Do not write a JSON toolCall in your message.",
        "modelName": "qwen-plus",
        "expectedOutput": "Final answer.",
        "allowedToolKeys": ["builtin.terminateTool"],
        "requiredToolKeys": ["builtin.terminateTool"],
        "toolChoicePolicy": "TERMINATE_REQUIRED"
      }
    ]
  }' | ConvertFrom-Json

$template.id
```

## Publish The Template

```powershell
$published = curl.exe -s -X POST "$BASE/api/published-agents" `
  -H "Content-Type: application/json" `
  -d "{
    `"templateId`": `"$($template.id)`",
    `"toolName`": `"apiCalc`",
    `"serviceGroup`": `"demo`",
    `"description`": `"API example calculator agent`",
    `"parameterSchemaJson`": `"{\`"type\`":\`"object\`",\`"properties\`":{\`"input\`":{\`"type\`":\`"string\`"},\`"inputParams\`":{\`"type\`":\`"object\`"}}}`",
    `"enabled`": true
  }" | ConvertFrom-Json

$published.id
```

The tool can now be called as:

```text
demo.apiCalc
```

## List Tools

```powershell
curl.exe -s "$BASE/api/tools"
curl.exe -s "$BASE/api/published-agents"
```

## Execute math.calcAnalysis

`math.calcAnalysis` is a sample Func-Agent. Its calculation step uses:

- `allowedToolKeys`: `["builtin.calculatorTool"]`
- `requiredToolKeys`: `["builtin.calculatorTool"]`
- `toolChoicePolicy`: `REQUIRED_ALL`

```powershell
$syncResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "Calculate exactly (12 + 8) * 3 / 5 and explain the result briefly.",
    "inputParams": {
      "expression": "(12 + 8) * 3 / 5"
    },
    "requestSource": "TEST",
    "conversationId": "api-demo-math",
    "uploadKey": "api-demo-upload"
  }' | ConvertFrom-Json

$syncResult
```

## Execute writing.articleSummary

```powershell
$summaryResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "writing",
    "toolName": "articleSummary",
    "input": "Mini-Lynxe uses templates, published tools, graph execution, model turns, and tool call records to build an extensible Func-Agent workstation.",
    "inputParams": {
      "language": "en"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$summaryResult
```

## Execute demo.parentCalcReporter

`demo.parentCalcReporter` calls `math.calcAnalysis` through `builtin.callFuncAgentTool`. The details response should include a parent ToolCallRecord with `toolKey=builtin.callFuncAgentTool` and a child run in `childRuns`.

```powershell
$parentResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "demo",
    "toolName": "parentCalcReporter",
    "input": "Ask math.calcAnalysis to calculate exactly 7 * (8 + 2), then report the result.",
    "inputParams": {
      "expression": "7 * (8 + 2)"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$parentResult
```

## Async Execution

```powershell
$submit = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameAsync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "Calculate exactly 9 * 9.",
    "inputParams": {
      "expression": "9 * 9"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$submit.runId
```

## Query Run Details

```powershell
curl.exe -s "$BASE/api/executor/details/$($syncResult.runId)"
curl.exe -s "$BASE/api/executor/details/$($parentResult.runId)"
```

The details response contains:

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

## Error Response

```json
{
  "error": "Bad Request",
  "message": "Tool policy not satisfied",
  "path": "/api/executor/executeByToolNameSync",
  "timestamp": "2026-05-06T12:00:00"
}
```
