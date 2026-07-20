[CmdletBinding()]
param(
    [string]$WildFlyHome = 'C:\WildFly',
    [string]$EnvFile,
    [int]$HttpPort = 3000
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($EnvFile)) { $EnvFile = Join-Path $ProjectRoot '.env' }
Push-Location $ProjectRoot
try {
    & mvn clean verify
    if ($LASTEXITCODE -ne 0) { throw 'La compilacion o las pruebas fallaron; no se desplegara el WAR.' }
    & (Join-Path $PSScriptRoot 'configure-wildfly.ps1') -WildFlyHome $WildFlyHome -EnvFile $EnvFile -HttpPort $HttpPort
} finally {
    Pop-Location
}
