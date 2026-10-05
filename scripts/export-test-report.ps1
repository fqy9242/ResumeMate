param(
    [string]$OutputDirectory = '',
    [string]$FrontendReport = ''
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$reportDirectory = Join-Path $root 'ResumeMate-backend\ResumeMate-web\target\surefire-reports'
if (-not $OutputDirectory) {
    $OutputDirectory = Join-Path $root ('docs\testing\evidence-' + (Get-Date -Format 'yyyy-MM-dd'))
}
if (-not $FrontendReport) {
    $FrontendReport = Join-Path $root 'ResumeMate-backend\ResumeMate-web\target\report-input\frontend-junit.xml'
}

function Read-SafeXml([string]$Path) {
    $settings = New-Object System.Xml.XmlReaderSettings
    $settings.DtdProcessing = [System.Xml.DtdProcessing]::Prohibit
    $settings.XmlResolver = $null
    $reader = [System.Xml.XmlReader]::Create($Path, $settings)
    try {
        $xml = New-Object System.Xml.XmlDocument
        $xml.XmlResolver = $null
        $xml.Load($reader)
        return ,$xml
    } finally {
        $reader.Dispose()
    }
}

function Test-Result($Node) {
    if ($Node.SelectSingleNode('./failure')) { return 'FAILED' }
    if ($Node.SelectSingleNode('./error')) { return 'ERROR' }
    if ($Node.SelectSingleNode('./skipped')) { return 'SKIPPED' }
    return 'PASSED'
}

function Markdown-Cell([string]$Value) {
    return $Value.Replace('|', '\|').Replace("`r", ' ').Replace("`n", ' ')
}

$candidates = @()
foreach ($file in (Get-ChildItem -LiteralPath $reportDirectory -Filter 'TEST-*.xml')) {
    $xml = Read-SafeXml $file.FullName
    $suite = $xml.DocumentElement.GetAttribute('name')
    $group = if ($suite.EndsWith('.LiveAiWorkflowIT')) { 'Live AI' }
        elseif ($suite.EndsWith('.LiveJobSearchIT')) { 'Live jobs' }
        elseif ($suite.EndsWith('Test')) { 'Backend regression' }
        else { continue }
    foreach ($node in $xml.SelectNodes('/testsuite/testcase')) {
        $candidates += [pscustomobject]@{
            Group = $group
            Suite = $suite
            Test = $node.GetAttribute('name')
            Seconds = [double]::Parse($node.GetAttribute('time'), [Globalization.CultureInfo]::InvariantCulture)
            Result = Test-Result $node
            SourceReport = $file.Name
            ReportTime = $file.LastWriteTime.ToString('o')
            Modified = $file.LastWriteTimeUtc
            Node = $node
        }
    }
}
# A focused rerun and a full run may both contain the same test; use the newest evidence.
$selected = @($candidates | Group-Object { $_.Suite + '#' + $_.Test } | ForEach-Object {
    $_.Group | Sort-Object Modified -Descending | Select-Object -First 1
})
if (-not $selected) { throw 'No backend JUnit evidence was found. Run Maven tests first.' }

$frontendFile = Get-Item -LiteralPath $FrontendReport
$frontend = Read-SafeXml $frontendFile.FullName
foreach ($node in $frontend.SelectNodes('//testcase')) {
    $selected += [pscustomobject]@{
        Group = 'Frontend regression'
        Suite = [IO.Path]::GetFileName($node.GetAttribute('file'))
        Test = $node.GetAttribute('name')
        Seconds = [double]::Parse($node.GetAttribute('time'), [Globalization.CultureInfo]::InvariantCulture)
        Result = Test-Result $node
        SourceReport = $frontendFile.Name
        ReportTime = $frontendFile.LastWriteTime.ToString('o')
        Node = $node
    }
}

$cases = @($selected | Sort-Object Group, Suite, Test | Select-Object Group, Suite, Test, Seconds, Result, SourceReport, ReportTime)
$groups = @($cases | Group-Object Group | ForEach-Object {
    [pscustomobject]@{
        Group = $_.Name
        Total = $_.Count
        Passed = @($_.Group | Where-Object Result -eq 'PASSED').Count
        Failed = @($_.Group | Where-Object Result -eq 'FAILED').Count
        Errors = @($_.Group | Where-Object Result -eq 'ERROR').Count
        Skipped = @($_.Group | Where-Object Result -eq 'SKIPPED').Count
    }
})

$timings = @()
$jobProbe = @()
foreach ($case in ($selected | Where-Object { $_.Group -in @('Live AI', 'Live jobs') })) {
    $output = $case.Node.SelectSingleNode('./system-out')
    if (-not $output) { continue }
    $template = ''
    $model = ''
    $timeout = 0
    foreach ($line in ($output.InnerText -split "`n")) {
        if ($line -match 'advisor prepared: template=([a-z0-9.-]+)') { $template = $Matches[1] }
        if ($line -match 'Spring AI request started: model=([^,]+),.*timeoutSeconds=(\d+)') {
            $model = $Matches[1]
            $timeout = [int]$Matches[2]
        }
        if ($line -match 'Spring AI request returned: elapsedMs=(\d+), responseChars=(\d+)') {
            $timings += [pscustomobject]@{
                Test = $case.Test; Template = $template; Model = $model
                TimeoutSeconds = $timeout; ElapsedMs = [int]$Matches[1]; ResponseChars = [int]$Matches[2]
                ReportTime = $case.ReportTime
            }
        }
        if ($line -match 'Live job search: source=([^,]+), details=(\d+), entries=(\d+), elapsedMs=(\d+)') {
            $jobProbe += [pscustomobject]@{
                Source = $Matches[1]; DetailCount = [int]$Matches[2]; SearchEntryCount = [int]$Matches[3]
                ElapsedMs = [int]$Matches[4]; ReportTime = $case.ReportTime
            }
        }
    }
}

$summary = [ordered]@{
    GeneratedAt = [DateTimeOffset]::Now.ToString('o')
    TimeZone = 'Asia/Shanghai'
    Groups = $groups
    Total = $cases.Count
    Passed = @($cases | Where-Object Result -eq 'PASSED').Count
    Failed = @($cases | Where-Object { $_.Result -in @('FAILED', 'ERROR') }).Count
    Skipped = @($cases | Where-Object Result -eq 'SKIPPED').Count
    AiRequests = $timings.Count
    JobProbe = $jobProbe
    Limitations = @(
        'JUnit and Node results are automated checks, not browser interaction or visual validation.',
        'AI timing is a single-run observation, not a throughput benchmark or provider SLA.',
        'Live tests isolate business queues and email; SMTP delivery was not verified.',
        'HTTP request bodies, credentials, JVM properties and raw logs are deliberately excluded.'
    )
}

[void](New-Item -ItemType Directory -Path $OutputDirectory -Force)
$cases | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'test-cases.csv') -NoTypeInformation -Encoding UTF8
$timings | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'ai-request-timings.csv') -NoTypeInformation -Encoding UTF8
$summary | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'summary.json') -Encoding UTF8

$markdown = @(
    '# Automated Test Evidence', '',
    'Generated from parsed JUnit reports. Newest evidence wins when a test was rerun.',
    'No request bodies, keys, passwords, JVM properties or raw logs are exported.', '',
    '| Group | Total | Passed | Failed | Errors | Skipped |',
    '| --- | ---: | ---: | ---: | ---: | ---: |'
)
foreach ($group in $groups) {
    $markdown += "| $($group.Group) | $($group.Total) | $($group.Passed) | $($group.Failed) | $($group.Errors) | $($group.Skipped) |"
}
$markdown += @('', '## Cases', '', '| Group | Suite | Test | Seconds | Result | Report Time |', '| --- | --- | --- | ---: | --- | --- |')
foreach ($case in $cases) {
    $seconds = $case.Seconds.ToString('0.000000', [Globalization.CultureInfo]::InvariantCulture)
    $markdown += "| $($case.Group) | $(Markdown-Cell $case.Suite) | $(Markdown-Cell $case.Test) | $seconds | $($case.Result) | $($case.ReportTime) |"
}
$markdown | Set-Content -LiteralPath (Join-Path $OutputDirectory 'test-cases.md') -Encoding UTF8
$groups | Format-Table -AutoSize
Write-Host "Sanitized evidence exported: $OutputDirectory"
if ($summary.Failed -gt 0 -or $summary.Skipped -gt 0) { exit 1 }
