param(
    [ValidateRange(1, 65535)]
    [int]$Port = 8080,
    [switch]$CheckOnly
)

$ErrorActionPreference = 'Stop'
$source = 'Process'
if ([string]::IsNullOrWhiteSpace($env:BIGO_AI_KEY)) {
    foreach ($scope in @('User', 'Machine')) {
        $value = [Environment]::GetEnvironmentVariable('BIGO_AI_KEY', $scope)
        if (-not [string]::IsNullOrWhiteSpace($value)) {
            $env:BIGO_AI_KEY = $value
            $source = $scope
            break
        }
    }
    $value = $null
}

if ([string]::IsNullOrWhiteSpace($env:BIGO_AI_KEY)) {
    Write-Warning 'BIGO_AI_KEY is missing. Real AI generation is unavailable; configure the key before demonstrating AI features.'
    if ($CheckOnly) { exit 1 }
} else {
    Write-Host "BIGO_AI_KEY configured (source: $source; value hidden)."
}
if ($CheckOnly) { exit 0 }

$backend = Join-Path (Split-Path -Parent $PSScriptRoot) 'ResumeMate-backend'
Push-Location -LiteralPath $backend
try {
    & mvn -pl ResumeMate-web -am spring-boot:run "-Dspring-boot.run.arguments=--server.port=$Port"
    $result = $LASTEXITCODE
} finally {
    Pop-Location
}
if ($result -ne 0) {
    Write-Warning "Backend stopped with exit code $result. Review the Maven output above before restarting."
}
if ([Environment]::GetCommandLineArgs() -notcontains '-NoExit') {
    exit $result
}
$global:LASTEXITCODE = $result
