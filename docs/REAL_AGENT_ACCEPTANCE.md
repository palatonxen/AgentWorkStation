# 真实 Agent 验收说明

本文档是 AgentWorkStation 作为真实 Java Agent 系统的最终验收说明。

## 前置条件

- 已安装 Java 17 或更高版本。
- Maven 已加入 `PATH`。
- `AI_DASHSCOPE_API_KEY` 中配置了有效 DashScope API Key。
- 当前机器可以访问 DashScope 服务。

验收过程会发起真实模型调用并消耗 DashScope 调用额度，可能产生费用。不要把它当作低成本单元测试替代品。

## 自动化冒烟验收

PowerShell：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
.\scripts\e2e_real_agent_smoke.ps1
```

脚本会执行以下步骤：

1. 检查 `AI_DASHSCOPE_API_KEY`。
2. 使用 `AGENT_WORKSTATION_INIT_SAMPLE_DATA=true` 启动应用。
3. 等待 `/api/tools` 可访问。
4. 执行 `math.calcAnalysis`。
5. 查询 run 详情，并确认存在 `builtin.calculatorTool` 调用。
6. 执行 `demo.parentCalcReporter`。
7. 查询 run 详情，并确认存在 `builtin.callFuncAgentTool` 调用和 child run。

应用日志写入：

```text
target/e2e-real-agent-app.out.log
target/e2e-real-agent-app.err.log
```

## 手动验收

启动应用：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
$env:AGENT_WORKSTATION_INIT_SAMPLE_DATA="true"
mvn spring-boot:run
```

执行示例计算 Agent：

```powershell
$BASE="http://localhost:18080"
$math = Invoke-RestMethod -Method Post -Uri "$BASE/api/executor/executeByToolNameSync" `
  -ContentType "application/json" `
  -Body '{
    "serviceGroup": "math",
    "toolName": "calcAnalysis",
    "input": "请精确计算 (12 + 8) * 3 / 5，并简要解释结果。",
    "inputParams": {"expression": "(12 + 8) * 3 / 5"},
    "requestSource": "TEST"
  }'
$math
```

确认计算工具调用：

```powershell
$mathDetail = Invoke-RestMethod -Method Get -Uri "$BASE/api/executor/details/$($math.runId)"
$mathDetail.toolCalls | Where-Object { $_.toolKey -eq "builtin.calculatorTool" }
```

执行父子 Agent：

```powershell
$parent = Invoke-RestMethod -Method Post -Uri "$BASE/api/executor/executeByToolNameSync" `
  -ContentType "application/json" `
  -Body '{
    "serviceGroup": "demo",
    "toolName": "parentCalcReporter",
    "input": "请调用 math.calcAnalysis 精确计算 7 * (8 + 2)，然后汇报结果。",
    "inputParams": {"expression": "7 * (8 + 2)"},
    "requestSource": "TEST"
  }'
$parent
```

确认 child run：

```powershell
$parentDetail = Invoke-RestMethod -Method Get -Uri "$BASE/api/executor/details/$($parent.runId)"
$parentDetail.toolCalls | Where-Object { $_.toolKey -eq "builtin.callFuncAgentTool" }
$parentDetail.childRuns
```

## Maven 验证

完整验证：

```powershell
$env:AI_DASHSCOPE_API_KEY="your-dashscope-api-key"
mvn test
```

该测试套件包含真实 Agent、LLM、ToolCallback、Graph、执行器、终止工具、策略和父子 Func-Agent 集成测试。缺少 `AI_DASHSCOPE_API_KEY` 会按设计失败。

## 预期能力

- 可以创建模板，并发布为可调用的 Func-Agent 工具。
- 发布工具通过 `GraphRunExecutor` 执行。
- Step 通过 `StepAgentFactory` 和 Spring AI 原生 tool calling 执行。
- 工具以 `ToolCallback` 形式暴露，并记录到 `ToolCallRecord`。
- `builtin.terminateTool` 可以结束 Graph workflow。
- `builtin.callFuncAgentTool` 可以把已发布 Func-Agent 作为子 run 调用。
- 详情页和详情 API 可以观察 Graph、Step、ModelTurn、ToolCall、ChildRun、最终结果和错误信息。
- 运行策略可以限制模型名、运行深度、工具暴露、模型调用次数、工具调用次数和步骤数量。

## 非目标

AgentWorkStation 仍是学习工作站，不是完整生产平台。当前尚未实现分布式调度、多租户权限、生产级密钥管理、持久队列恢复、全局限流协调、可观测性导出、人工审批流和真实 MCP 网关。
