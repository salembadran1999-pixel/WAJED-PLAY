param([string]$PhpExe = 'C:\php\php.exe')
$ErrorActionPreference = 'Stop'
$worker = Join-Path $PSScriptRoot 'smart-host-monitor.php'
if (!(Test-Path -LiteralPath $PhpExe) -or !(Test-Path -LiteralPath $worker)) { throw 'PHP CLI or monitor script not found.' }
& $PhpExe -l $worker
if ($LASTEXITCODE -ne 0) { throw 'PHP syntax test failed.' }
& $PhpExe $worker
if ($LASTEXITCODE -ne 0) { throw 'Monitor preflight failed.' }
$action = New-ScheduledTaskAction -Execute $PhpExe -Argument ('"{0}"' -f $worker)
$trigger = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes 1) -RepetitionDuration (New-TimeSpan -Days 3650)
$settings = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 2)
Register-ScheduledTask -TaskName 'WAJED Smart Host Diagnostics' -Action $action -Trigger $trigger -Settings $settings -User SYSTEM -RunLevel Limited -Force | Out-Null
Start-ScheduledTask -TaskName 'WAJED Smart Host Diagnostics'
Write-Host 'WAJED Smart Host Diagnostics: registered and started.'
