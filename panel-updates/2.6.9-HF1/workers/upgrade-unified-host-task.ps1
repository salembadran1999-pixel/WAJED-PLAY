[CmdletBinding()]
param(
    [ValidateSet('Install','Rollback','Status','Diagnose')][string]$Mode = 'Install',
    [string]$PhpExe = 'C:\php\php.exe'
)
$ErrorActionPreference = 'Stop'
$legacy = @('WAJED-Host-Monitor','WAJED Smart Host Diagnostics')
$unified = 'WAJED Unified Host Engine'
$worker = Join-Path $PSScriptRoot 'unified-host-engine.php'
$guardDir = Join-Path $env:ProgramData 'WAJED\monitor'
$stateFile = Join-Path $guardDir 'unified-task-2.6.9.json'
$diagnosticLog = Join-Path $guardDir 'unified-engine-hf1.log'
$preflightTask = 'WAJED Unified HF1 Preflight'
$taskPath = '\'
$principal = New-Object Security.Principal.WindowsPrincipal([Security.Principal.WindowsIdentity]::GetCurrent())
if (!$principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { throw 'Run this script as Administrator.' }

function Get-RootTask([string]$Name) {
    Get-ScheduledTask -TaskName $Name -TaskPath $taskPath -ErrorAction SilentlyContinue
}
function Wait-Idle([string[]]$Names, [int]$Seconds = 180) {
    # Query running instances via the scheduler COM API, even after disabling a task.
    $service = New-Object -ComObject 'Schedule.Service'
    $service.Connect()
    $deadline = (Get-Date).AddSeconds($Seconds)
    do {
        $instances = $service.GetRunningTasks(1)
        $busy = $false
        for ($i=1; $i -le $instances.Count; $i++) {
            if ($Names -contains $instances.Item($i).Name -and $instances.Item($i).Path -eq ('\' + $instances.Item($i).Name)) { $busy = $true }
        }
        if (!$busy) { return }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)
    throw 'A monitoring task is still running. No worker was forcibly stopped; retry after it finishes.'
}
function Show-WorkerLog {
    if (Test-Path -LiteralPath $diagnosticLog -PathType Leaf) {
        Write-Host 'Recent safe worker diagnostics (UTC):'
        Get-Content -LiteralPath $diagnosticLog -Tail 18 -ErrorAction SilentlyContinue | Write-Host
    } else { Write-Warning 'No worker log. Check access to the original monitor directory.' }
}
function Invoke-VerifiedTask([string]$Name,[int]$Seconds=180) {
    $before = (Get-ScheduledTaskInfo -TaskName $Name -TaskPath $taskPath).LastRunTime
    # LastRunTime has second resolution. Avoid a same-second comparison on retries.
    Start-Sleep -Seconds 2
    Start-ScheduledTask -TaskName $Name -TaskPath $taskPath
    $deadline=(Get-Date).AddSeconds($Seconds)
    do {
        Start-Sleep -Seconds 2
        $info=Get-ScheduledTaskInfo -TaskName $Name -TaskPath $taskPath
        $t=Get-RootTask $Name
        if ($info.LastRunTime -gt $before -and $t.State -eq 'Ready') { return [int64]$info.LastTaskResult }
    } while ((Get-Date) -lt $deadline)
    throw 'Task result could not be verified before timeout.'
}
function Invoke-SystemPreflight {
    # On-demand temporary task under the exact identity used by the final task.
    # No legacy schedules are disabled, and worker --diagnose executes no service stages.
    if (Get-RootTask $preflightTask) { throw 'A prior HF1 preflight task exists; review it before retrying.' }
    $action=New-ScheduledTaskAction -Execute $PhpExe -Argument ('"' + $worker + '" --diagnose') -WorkingDirectory $PSScriptRoot
    $settings=New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -ExecutionTimeLimit (New-TimeSpan -Minutes 2)
    $created=$false
    try {
        Register-ScheduledTask -TaskName $preflightTask -TaskPath $taskPath -Action $action -Settings $settings -User SYSTEM -RunLevel Limited | Out-Null
        $created=$true
        $code=75
        for($attempt=1;$attempt -le 3 -and $code -eq 75;$attempt++){
            $code=Invoke-VerifiedTask $preflightTask 65
            if($code -eq 75){Write-Warning 'Original monitor or SQLite busy. Retrying safe preflight.';Start-Sleep -Seconds 5}
        }
        if($code -ne 0){throw "SYSTEM preflight failed: $code. Original schedules not changed."}
        Write-Host 'SYSTEM preflight passed. No monitoring stages executed.'
    } catch { Show-WorkerLog; throw }
    finally {
        if($created){
            Disable-ScheduledTask -TaskName $preflightTask -TaskPath $taskPath | Out-Null
            Wait-Idle @($preflightTask)
            Unregister-ScheduledTask -TaskName $preflightTask -TaskPath $taskPath -Confirm:$false
        }
    }
}
function Restore-Legacy {
    if (!(Test-Path -LiteralPath $stateFile -PathType Leaf)) { throw 'No saved 2.6.9 task state. Existing tasks were not changed.' }
    $saved = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json
    if ($saved.version -ne '2.6.9' -or @($saved.tasks).Count -ne 2) { throw 'Invalid rollback state.' }
    foreach ($name in $legacy) {
        $entry = @($saved.tasks | Where-Object { $_.name -eq $name })
        if ($entry.Count -ne 1 -or $entry[0].enabled -isnot [bool] -or !(Get-RootTask $name)) { throw 'A legacy task is missing or rollback state is invalid.' }
    }
    $new = Get-RootTask $unified
    if ($new) {
        $argsExpected = '"' + $worker + '"'
        if (@($new.Actions).Count -ne 1 -or $new.Actions[0].Arguments -ne $argsExpected -or $new.Actions[0].Execute -ne $saved.php) { throw 'Unified task definition changed externally; rollback requires review.' }
        Disable-ScheduledTask -TaskName $unified -TaskPath $taskPath | Out-Null
        Wait-Idle @($unified)
        Unregister-ScheduledTask -TaskName $unified -TaskPath $taskPath -Confirm:$false
    }
    foreach ($name in $legacy) {
        $entry = @($saved.tasks | Where-Object { $_.name -eq $name })[0]
        if ($entry.enabled) { Enable-ScheduledTask -TaskName $name -TaskPath $taskPath | Out-Null }
        else { Disable-ScheduledTask -TaskName $name -TaskPath $taskPath | Out-Null }
    }
    $archive = Join-Path $guardDir ('unified-task-rollback-' + (Get-Date -Format 'yyyyMMdd-HHmmssfff') + '.json')
    Move-Item -LiteralPath $stateFile -Destination $archive
    Write-Host 'Rollback complete. Original task enabled/disabled states restored; database unchanged by rollback.'
}
if ($Mode -eq 'Status') {
    foreach ($name in @($legacy + $unified)) {
        $t = Get-RootTask $name
        if ($t) {
            $info = Get-ScheduledTaskInfo -TaskName $name -TaskPath $taskPath
            [pscustomobject]@{TaskName=$name;State=$t.State;LastTaskResult=$info.LastTaskResult;LastRunTime=$info.LastRunTime;NextRunTime=$info.NextRunTime}
        }
    }
    return
}
# Serialize administrator upgrade/rollback invocations; old workers have separate PHP locks.
$mutex = New-Object System.Threading.Mutex($false,'Global\WAJED-Unified-Host-Task-269')
$owned = $false
try {
    try { $owned = $mutex.WaitOne(0) } catch [System.Threading.AbandonedMutexException] { $owned = $true }
    if (!$owned) { throw 'Another unified-host upgrade or rollback is running.' }
    if ($Mode -eq 'Rollback') { Restore-Legacy; return }
    if (!(Test-Path -LiteralPath $PhpExe -PathType Leaf) -or !(Test-Path -LiteralPath $worker -PathType Leaf)) { throw 'PHP CLI or unified worker missing.' }
    if (!(Test-Path -LiteralPath (Join-Path $guardDir 'guard.php') -PathType Leaf)) { throw 'Original SHADOW guard is missing. Both old tasks remain untouched.' }
    $PhpExe = (Resolve-Path -LiteralPath $PhpExe).Path
    if ($Mode -eq 'Diagnose') {
        $code=75
        for($attempt=1;$attempt -le 3 -and $code -eq 75;$attempt++){
            & $PhpExe $worker --diagnose
            $code=$LASTEXITCODE
            if($code -eq 75){Start-Sleep -Seconds 5}
        }
        if ($code -ne 0) { Show-WorkerLog; throw "Administrator preflight failed: $code. Original tasks unchanged." }
        Invoke-SystemPreflight; Show-WorkerLog; return
    }
    if ((Test-Path -LiteralPath $stateFile) -or (Get-RootTask $unified)) { throw 'A previous migration or unified task exists. Use -Mode Status or -Mode Rollback first.' }
    $snapshot = @()
    foreach ($name in $legacy) {
        $t = Get-RootTask $name
        if (!$t) { throw "Required legacy task missing: $name" }
        $snapshot += [pscustomobject]@{name=$name;enabled=[bool]$t.Settings.Enabled}
    }
    # Preflight before touching either schedule. Runs the existing guard, then reads schema.
    & $PhpExe -l $worker
    if ($LASTEXITCODE -ne 0) { throw 'Unified worker PHP syntax check failed.' }
    & $PhpExe $worker --check
    if ($LASTEXITCODE -ne 0) { Show-WorkerLog; throw 'Preflight failed. Original tasks were not changed.' }
    Invoke-SystemPreflight
    $state = [pscustomobject]@{version='2.6.9';php=$PhpExe;tasks=$snapshot}
    $temp = $stateFile + '.tmp-' + [Guid]::NewGuid().ToString('N')
    try {
        $state | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $temp -Encoding UTF8
        Move-Item -LiteralPath $temp -Destination $stateFile
    } finally { if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp } }
    try {
        foreach ($name in $legacy) { Disable-ScheduledTask -TaskName $name -TaskPath $taskPath | Out-Null }
        Wait-Idle $legacy
        $action = New-ScheduledTaskAction -Execute $PhpExe -Argument ('"' + $worker + '"') -WorkingDirectory $PSScriptRoot
        $trigger = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(5) -RepetitionInterval (New-TimeSpan -Minutes 1) -RepetitionDuration (New-TimeSpan -Days 3650)
        $settings = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 10)
        Register-ScheduledTask -TaskName $unified -TaskPath $taskPath -Action $action -Trigger $trigger -Settings $settings -User SYSTEM -RunLevel Limited | Out-Null
        $code=75
        for($attempt=1;$attempt -le 3 -and $code -eq 75;$attempt++){
            $code=Invoke-VerifiedTask $unified 180
            if($code -eq 75){Write-Warning 'Worker deferred due to contention.';Start-Sleep -Seconds 3}
        }
        if($code -ne 0){Show-WorkerLog;throw "First unified run failed: $code. See structured HF1 diagnostics."}
        Write-Host 'WAJED Unified Host Engine installed and first run passed. Both legacy schedules are disabled, not deleted.'
    } catch {
        $failure = $_
        Show-WorkerLog
        try { Restore-Legacy } catch { Write-Warning 'Automatic rollback did not finish. Do not manually enable legacy workers while unified is running. Run -Mode Rollback after it stops.'; Write-Warning $_.Exception.Message }
        throw $failure
    }
} finally {
    if ($owned) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
