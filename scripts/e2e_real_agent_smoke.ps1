param(
    [string]$BaseUrl = "http://localhost:18080",
    [int]$StartupTimeoutSeconds = 120,
    [int]$PollTimeoutSeconds = 120
)

$ErrorActionPreference = "Stop"

function Fail($Message) {
    throw "[E2E] $Message"
}

function Invoke-JsonPost($Url, $Body) {
    $json = $Body | ConvertTo-Json -Depth 20
    Invoke-RestMethod -Method Post -Uri $Url -ContentType "application/json" -Body $json
}

function Wait-ForApp($Url, $TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        try {
            Invoke-RestMethod -Method Get -Uri "$Url/api/tools" | Out-Null
            return
        } catch {
            Start-Sleep -Seconds 2
        }
    } while ((Get-Date) -lt $deadline)

    Fail "Application did not become ready within $TimeoutSeconds seconds."
}

function Wait-ForTerminalRun($Url, $RunId, $TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        $detail = Invoke-RestMethod -Method Get -Uri "$Url/api/executor/details/$RunId"
        if ($detail.status -eq "COMPLETED" -or $detail.status -eq "FAILED") {
            return $detail
        }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)

    Fail "Run $RunId did not reach a terminal status within $TimeoutSeconds seconds."
}

function Wait-ForSampleData($Url, $TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        try {
            $published = @(Invoke-RestMethod -Method Get -Uri "$Url/api/published-agents")
            $hasMath = @($published | Where-Object { $_.serviceGroup -eq "math" -and $_.toolName -eq "calcAnalysis" }).Count -gt 0
            $hasParent = @($published | Where-Object { $_.serviceGroup -eq "demo" -and $_.toolName -eq "parentCalcReporter" }).Count -gt 0
            if ($hasMath -and $hasParent) {
                return
            }
        } catch {
            Start-Sleep -Seconds 2
        }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)

    Fail "Sample data was not initialized within $TimeoutSeconds seconds."
}

function Get-BaseUri($Url) {
    try {
        return [System.Uri]$Url
    } catch {
        Fail "BaseUrl must be a valid URL: $Url"
    }
}

function Assert-PortFree($Uri) {
    $port = $Uri.Port
    $listeners = @(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
    if ($listeners.Count -gt 0) {
        $processes = ($listeners | ForEach-Object { $_.OwningProcess } | Sort-Object -Unique) -join ", "
        Fail "Port $port is already in use by process id(s): $processes. Stop that app or run this script with another BaseUrl."
    }
}

function Stop-ProcessTree($ProcessId) {
    if ($null -eq $ProcessId) {
        return
    }
    $children = @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$ProcessId" -ErrorAction SilentlyContinue)
    foreach ($child in $children) {
        Stop-ProcessTree $child.ProcessId
    }
    Stop-Process -Id $ProcessId -Force -ErrorAction SilentlyContinue
}

function Stop-PortListeners($Port) {
    $listeners = @(Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
    foreach ($listener in $listeners) {
        Stop-ProcessTree $listener.OwningProcess
    }
}

if ([string]::IsNullOrWhiteSpace($env:AI_DASHSCOPE_API_KEY)) {
    Fail "AI_DASHSCOPE_API_KEY is required for the real Agent smoke test."
}

$baseUri = Get-BaseUri $BaseUrl
Assert-PortFree $baseUri

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$targetDir = Join-Path $repoRoot "target"
New-Item -ItemType Directory -Force -Path $targetDir | Out-Null

$mvnCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($null -eq $mvnCommand) {
    $mvnCommand = Get-Command mvn -ErrorAction SilentlyContinue
}
if ($null -eq $mvnCommand) {
    Fail "Maven command was not found on PATH."
}

$stdout = Join-Path $targetDir "e2e-real-agent-app.out.log"
$stderr = Join-Path $targetDir "e2e-real-agent-app.err.log"
$env:AGENT_WORKSTATION_INIT_SAMPLE_DATA = "true"
$env:SERVER_PORT = "$($baseUri.Port)"
if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL)) {
    $env:SPRING_DATASOURCE_URL = "jdbc:h2:mem:agent-workstation-e2e;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false"
}

Write-Host "[E2E] Starting AgentWorkStation with sample data enabled..."
$process = Start-Process `
    -FilePath $mvnCommand.Source `
    -ArgumentList @("spring-boot:run") `
    -WorkingDirectory $repoRoot `
    -RedirectStandardOutput $stdout `
    -RedirectStandardError $stderr `
    -PassThru

try {
    Wait-ForApp -Url $BaseUrl -TimeoutSeconds $StartupTimeoutSeconds
    Wait-ForSampleData -Url $BaseUrl -TimeoutSeconds $StartupTimeoutSeconds

    Write-Host "[E2E] Executing math.calcAnalysis..."
    $mathResult = Invoke-JsonPost "$BaseUrl/api/executor/executeByToolNameSync" @{
        serviceGroup = "math"
        toolName = "calcAnalysis"
        input = "Calculate exactly (12 + 8) * 3 / 5 and explain the result briefly."
        inputParams = @{
            expression = "(12 + 8) * 3 / 5"
        }
        requestSource = "TEST"
        conversationId = "e2e-math"
        uploadKey = "e2e-upload"
    }
    if ($mathResult.status -ne "COMPLETED") {
        Fail "math.calcAnalysis did not complete. Status=$($mathResult.status), Error=$($mathResult.errorMessage)"
    }

    $mathDetail = Invoke-RestMethod -Method Get -Uri "$BaseUrl/api/executor/details/$($mathResult.runId)"
    $calculatorCalls = @($mathDetail.toolCalls | Where-Object { $_.toolKey -eq "builtin.calculatorTool" })
    if ($calculatorCalls.Count -lt 1) {
        Fail "math.calcAnalysis detail did not include builtin.calculatorTool."
    }
    Write-Host "[E2E] math.calcAnalysis runId=$($mathResult.runId) calculatorTool calls=$($calculatorCalls.Count)"

    Write-Host "[E2E] Executing demo.parentCalcReporter..."
    $parentSubmit = Invoke-JsonPost "$BaseUrl/api/executor/executeByToolNameAsync" @{
        serviceGroup = "demo"
        toolName = "parentCalcReporter"
        input = "Ask math.calcAnalysis to calculate exactly 7 * (8 + 2), then report the result."
        inputParams = @{
            expression = "7 * (8 + 2)"
        }
        requestSource = "TEST"
        conversationId = "e2e-parent"
        uploadKey = "e2e-upload"
    }

    $parentDetail = Wait-ForTerminalRun -Url $BaseUrl -RunId $parentSubmit.runId -TimeoutSeconds $PollTimeoutSeconds
    if ($parentDetail.status -ne "COMPLETED") {
        Fail "demo.parentCalcReporter did not complete. Status=$($parentDetail.status), Error=$($parentDetail.errorMessage)"
    }

    $funcAgentCalls = @($parentDetail.toolCalls | Where-Object {
        $_.toolKey -eq "builtin.callFuncAgentTool" -and -not [string]::IsNullOrWhiteSpace($_.childRunId)
    })
    if ($funcAgentCalls.Count -lt 1) {
        Fail "demo.parentCalcReporter detail did not include a child run on builtin.callFuncAgentTool."
    }
    if (@($parentDetail.childRuns).Count -lt 1) {
        Fail "demo.parentCalcReporter detail did not include childRuns."
    }

    Write-Host "[E2E] demo.parentCalcReporter runId=$($parentSubmit.runId) childRuns=$(@($parentDetail.childRuns).Count)"
    Write-Host "[E2E] Real Agent smoke test passed."
} finally {
    if ($process -and -not $process.HasExited) {
        Write-Host "[E2E] Stopping AgentWorkStation process $($process.Id)..."
        Stop-ProcessTree $process.Id
    }
    Stop-PortListeners $baseUri.Port
}
