[CmdletBinding()]
param(
    [ValidateSet('Install','Rollback','Status')][string]$Mode = 'Install',
    [string]$PhpExe = 'C:\php\php.exe'
)
$ErrorActionPreference = 'Stop'
$legacy = @('WAJED-Host-Monitor','WAJED Smart Host Diagnostics')
$unified = 'WAJED Unified Host Engine'
$worker = Join-Path $PSScriptRoot 'unified-host-engine.php'
$guardDir = Join-Path $env:ProgramData 'WAJED\monitor'
$stateFile = Join-Path $guardDir 'unified-task-2.6.9.json'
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
    if ((Test-Path -LiteralPath $stateFile) -or (Get-RootTask $unified)) { throw 'A previous migration or unified task exists. Use -Mode Status or -Mode Rollback first.' }
    $PhpExe = (Resolve-Path -LiteralPath $PhpExe).Path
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
    if ($LASTEXITCODE -ne 0) { throw 'Preflight failed. Original tasks were not changed.' }
    $state = [pscustomobject]@{version='2.6.9';php=$PhpExe;tasks=$snapshot}
    $temp = $stateFile + '.tmp-' + [Guid]::NewGuid().ToString('N')
    try {
        $state | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $temp -Encoding UTF8
        Move-Item -LiteralPath $temp -Destination $stateFile
    } finally { if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp } }
    try {
        foreach ($name in $legacy) { Disable-ScheduledTask -TaskName $name -TaskPath $taskPath | Out-Null }
        Wait-Idle $legacy
        $action = New-ScheduledTaskAction -Execute $PhpExe -Argument ('"' + $worker + '"')
        $trigger = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(5) -RepetitionInterval (New-TimeSpan -Minutes 1) -RepetitionDuration (New-TimeSpan -Days 3650)
        $settings = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 10)
        Register-ScheduledTask -TaskName $unified -TaskPath $taskPath -Action $action -Trigger $trigger -Settings $settings -User SYSTEM -RunLevel Limited | Out-Null
        $before = (Get-ScheduledTaskInfo -TaskName $unified -TaskPath $taskPath).LastRunTime
        Start-ScheduledTask -TaskName $unified -TaskPath $taskPath
        $deadline = (Get-Date).AddSeconds(180)
        $verified = $false
        do {
            Start-Sleep -Seconds 2
            $info = Get-ScheduledTaskInfo -TaskName $unified -TaskPath $taskPath
            $t = Get-RootTask $unified
            if ($info.LastRunTime -gt $before -and $t.State -eq 'Ready') {
                if ($info.LastTaskResult -ne 0) { throw "First unified run failed: $($info.LastTaskResult)" }
                $verified = $true; break
            }
        } while ((Get-Date) -lt $deadline)
        if (!$verified) {
            # Do not forcibly stop a long-running first cycle; disable then drain during rollback.
            throw 'First run could not be verified within 180 seconds.'
        }
        Write-Host 'WAJED Unified Host Engine installed and first run passed. Both legacy schedules are disabled, not deleted.'
    } catch {
        $failure = $_
        try { Restore-Legacy } catch { Write-Warning 'Automatic rollback did not finish. Do not manually enable legacy workers while unified is running. Run -Mode Rollback after it stops.'; Write-Warning $_.Exception.Message }
        throw $failure
    }
} finally {
    if ($owned) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
