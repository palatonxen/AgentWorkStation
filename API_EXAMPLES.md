# API 示例

以下示例假设应用运行在：

```text
http://localhost:18080
```

示例使用 PowerShell 的 `curl.exe`，可以直接复制执行。PowerShell 中 `curl` 可能是别名，建议明确使用 `curl.exe`。

## 1. 创建模板 curl

```powershell
$BASE="http://localhost:18080"

$template = curl.exe -s -X POST "$BASE/api/templates" `
  -H "Content-Type: application/json" `
  -d '{
    "name": "API 示例总结模板",
    "description": "用于 API 示例的两步总结模板",
    "outputSpec": "输出简短 Markdown 总结",
    "maxStepsPerAgent": 2,
    "steps": [
      {
        "stepOrder": 1,
        "agentName": "主题识别 Agent",
        "instruction": "识别用户输入的主题。",
        "modelName": "qwen-plus",
        "expectedOutput": "一句话主题",
        "allowedToolKeys": ["builtin.observationTool"]
      },
      {
        "stepOrder": 2,
        "agentName": "总结生成 Agent",
        "instruction": "生成最终总结；完成后可以调用 terminateTool。",
        "modelName": "qwen-plus",
        "expectedOutput": "Markdown 总结",
        "allowedToolKeys": ["builtin.markdownTool", "builtin.terminateTool"]
      }
    ]
  }' | ConvertFrom-Json

$template.id
```

## 2. 发布模板 curl

```powershell
$published = curl.exe -s -X POST "$BASE/api/published-agents" `
  -H "Content-Type: application/json" `
  -d "{
    `"templateId`": `"$($template.id)`",
    `"toolName`": `"apiSummary`",
    `"serviceGroup`": `"demo`",
    `"description`": `"API 示例总结工具`",
    `"parameterSchemaJson`": `"{\`"type\`":\`"object\`",\`"properties\`":{\`"input\`":{\`"type\`":\`"string\`"}}}`",
    `"enabled`": true
  }" | ConvertFrom-Json

$published.id
```

发布后可通过以下标识调用：

```text
demo.apiSummary
```

## 3. 查询工具 curl

查询内置工具注册表：

```powershell
curl.exe -s "$BASE/api/tools"
```

查询已发布 Func-Agent 工具：

```powershell
curl.exe -s "$BASE/api/published-agents"
```

## 4. 同步执行 curl

```powershell
$syncResult = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "demo",
    "toolName": "apiSummary",
    "input": "请总结：Mini-Lynxe 通过模板、发布工具、执行上下文和执行记录来演示 Agent 工作站的核心机制。",
    "inputParams": {
      "language": "zh-CN",
      "style": "short"
    },
    "requestSource": "TEST",
    "conversationId": "api-demo-conversation",
    "uploadKey": "api-demo-upload"
  }' | ConvertFrom-Json

$syncResult
```

返回结果包含：

```text
runId
status
finalResult
errorMessage
```

## 5. 异步执行 curl

```powershell
$submit = curl.exe -s -X POST "$BASE/api/executor/executeByToolNameAsync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "demo",
    "toolName": "apiSummary",
    "input": "异步执行示例：请给出一句话总结。",
    "inputParams": {
      "mode": "async"
    },
    "requestSource": "TEST"
  }' | ConvertFrom-Json

$submit.runId
```

异步接口会立即返回 `runId`，后台继续执行。

## 6. 查询详情 curl

查询同步执行详情：

```powershell
curl.exe -s "$BASE/api/executor/details/$($syncResult.runId)"
```

查询异步执行详情：

```powershell
curl.exe -s "$BASE/api/executor/details/$($submit.runId)"
```

详情结构是：

```text
Run
  Steps
    ThinkActs
      ToolCalls
```

## 示例数据工具调用

如果已启用示例数据，可以直接调用文章总结助手：

```powershell
curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "writing",
    "toolName": "articleSummary",
    "input": "请总结：这是一个学习版 Func-Agent 工作站。",
    "inputParams": {
      "language": "zh-CN"
    },
    "requestSource": "TEST"
  }'
```

也可以调用计算分析助手：

```powershell
curl.exe -s -X POST "$BASE/api/executor/executeByToolNameSync" `
  -H "Content-Type: application/json" `
  -d '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "请计算 (12 + 8) * 3 / 5。",
    "inputParams": {
      "expression": "(12 + 8) * 3 / 5"
    },
    "requestSource": "TEST"
  }'
```

## 错误响应格式

统一错误响应：

```json
{
  "error": "Bad Request",
  "message": "Tool is not allowed in current step: builtin.calculatorTool",
  "path": "/api/executor/executeByToolNameSync",
  "timestamp": "2026-05-06T12:00:00"
}
```

前端不会收到完整堆栈。
