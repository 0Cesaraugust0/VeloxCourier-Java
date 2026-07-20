[CmdletBinding()]
param([string]$BaseUrl = 'http://localhost:3000')
$ErrorActionPreference = 'Stop'
$live = Invoke-RestMethod "$BaseUrl/api/health/live" -TimeoutSec 5
$ready = Invoke-RestMethod "$BaseUrl/api/health/ready" -TimeoutSec 5
if (-not $live.ok -or -not $ready.ok) { throw 'La aplicacion o SQL Server no estan disponibles.' }
Write-Host "Liveness: OK | Servicio: $($live.service)"
Write-Host "Readiness: OK | Base de datos: $($ready.database)"
