param(
    [string]$BackendUrl = 'http://127.0.0.1:8080',
    [string]$FrontendUrl = 'http://127.0.0.1:5173',
    [switch]$EnvironmentOnly
)

$ErrorActionPreference = 'Stop'
$script:Failures = 0
$script:Warnings = 0

function Report([string]$Level, [string]$Message) {
    Write-Host "[$Level] $Message"
    if ($Level -eq 'FAIL') { $script:Failures++ }
    if ($Level -eq 'WARN') { $script:Warnings++ }
}

function Check-Variable([string]$Name, [bool]$Required, [string]$DefaultValue = '') {
    $present = @()
    foreach ($scope in @('Process', 'User', 'Machine')) {
        if (-not [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($Name, $scope))) {
            $present += $scope
        }
    }
    if ($present -contains 'Process') {
        Report 'OK' "$Name configured (source: $($present -join ', '); value hidden)"
    } elseif ($present.Count -gt 0) {
        $hint = if ($Name -eq 'BIGO_AI_KEY') { 'run.bat loads this key automatically; direct Maven launches must inherit it.' } else { 'Reopen the terminal before starting services.' }
        Report 'WARN' "$Name exists in $($present -join ', '), but is not inherited by this terminal. $hint"
    } elseif ($Required) {
        Report 'FAIL' "$Name missing; real AI generation cannot be verified."
    } elseif ($DefaultValue) {
        Report 'OK' "$Name not overridden; using application.yml default: $DefaultValue"
    } else {
        Report 'WARN' "$Name missing; configure it if this feature is included in the demonstration."
    }
}

function Check-Tcp([string]$Label, [string]$Server, [int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $connection = $client.ConnectAsync($Server, $Port)
        if (-not $connection.Wait(2000)) { throw 'Connection timed out' }
        Report 'OK' "$Label reachable at ${Server}:$Port"
    } catch {
        Report 'FAIL' "$Label unavailable at ${Server}:$Port"
    } finally {
        $client.Dispose()
    }
}

function Check-Http([string]$Label, [string]$Url, [int]$ExpectedStatus) {
    $status = 0
    try {
        $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
        $status = [int]$response.StatusCode
    } catch {
        if ($null -ne $_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
    }
    if ($status -eq $ExpectedStatus) {
        Report 'OK' "$Label HTTP $status"
    } else {
        Report 'FAIL' "$Label HTTP $status (expected $ExpectedStatus)"
    }
}

Write-Host 'ResumeMate demonstration preflight (no browser, no secrets, no test email)'
foreach ($name in @('java', 'mvn', 'node', 'npm')) {
    if (Get-Command $name -ErrorAction SilentlyContinue) { Report 'OK' "$name available" }
    else { Report 'FAIL' "$name missing from PATH" }
}
Check-Variable 'BIGO_AI_KEY' $true
Check-Variable 'OPENAI_BASE_URL' $false 'https://api.deepseek.com'
Check-Variable 'OPENAI_CHAT_MODEL' $false 'deepseek-v4-pro'
foreach ($name in @('RESUMEMATE_MAIL_HOST', 'RESUMEMATE_MAIL_USERNAME', 'RESUMEMATE_MAIL_PASSWORD')) {
    Check-Variable $name $false
}
if (-not $EnvironmentOnly) {
    Check-Http 'Frontend' ($FrontendUrl.TrimEnd('/') + '/') 200
    Check-Http 'Backend authentication guard' ($BackendUrl.TrimEnd('/') + '/api/resume-documents') 401
    if ([string]::IsNullOrWhiteSpace($env:DB_URL)) { Check-Tcp 'MySQL' '127.0.0.1' 3306 }
    else { Report 'WARN' 'Custom DB_URL configured; database credentials are verified by backend integration tests, not this script.' }
    if ($env:RESUMEMATE_REDIS_ENABLED -ne 'false') {
        $redisHost = if ($env:REDIS_HOST) { $env:REDIS_HOST } else { '127.0.0.1' }
        $redisPort = if ($env:REDIS_PORT) { [int]$env:REDIS_PORT } else { 6379 }
        Check-Tcp 'Redis' $redisHost $redisPort
    }
}
Write-Host "Summary: $script:Failures failure(s), $script:Warnings warning(s)."
Write-Host 'This check does not prove vendor AI/SMTP availability or UI interaction correctness. Run a real generation and email test before the demonstration.'
if ($script:Failures -gt 0) { exit 1 }
