[CmdletBinding()]
param(
    [string]$ProjectRoot = 'C:\Users\joune\Documents\VC!Java',
    [string]$RunAt = '02:00'
)
$script = Join-Path $ProjectRoot 'maintenance\backup-sqlserver.ps1'
if (-not (Test-Path -LiteralPath $script)) { throw "No existe $script" }
$action = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$script`""
$trigger = New-ScheduledTaskTrigger -Daily -At $RunAt
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Hours 2)
Register-ScheduledTask -TaskName 'VeloxCourier-BackupDiario' -Action $action -Trigger $trigger -Settings $settings -Description 'Respaldo SQL Server y verificacion de Velox Courier' -Force
Write-Host 'Tarea VeloxCourier-BackupDiario registrada.'
