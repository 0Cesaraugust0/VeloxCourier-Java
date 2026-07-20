[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$BackupFile,
    [string]$EnvFile,
    [string]$TargetDatabase = 'velox_courier_restore_test'
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($EnvFile)) { $EnvFile = Join-Path $ProjectRoot '.env' }
if (-not (Test-Path -LiteralPath $BackupFile)) { throw "No existe el respaldo: $BackupFile" }
function Read-DotEnv([string]$Path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $Path) {
        if ($line -match '^\s*([^#=]+)=(.*)$') { $values[$matches[1].Trim()] = $matches[2].Trim().Trim('"').Trim("'") }
    }
    return $values
}
$config = Read-DotEnv $EnvFile
$server = "$($config.DB_SERVER),$($config.DB_PORT)"
$list = & sqlcmd -S $server -U $config.DB_USER -P $config.DB_PASSWORD -W -s '|' -h -1 -Q "RESTORE FILELISTONLY FROM DISK=N'$BackupFile';"
if ($LASTEXITCODE -ne 0) { throw 'No se pudo leer el respaldo.' }
$files = $list | Where-Object { $_ -match '\|' }
$dataLogical = ($files[0] -split '\|')[0].Trim()
$logLogical = ($files | Where-Object { $_ -match '\|L\|' } | Select-Object -First 1 -ErrorAction SilentlyContinue)
if ($logLogical) { $logLogical = ($logLogical -split '\|')[0].Trim() } else { $logLogical = ($files[1] -split '\|')[0].Trim() }
$dataPath = "C:\SQLData\$TargetDatabase.mdf"
$logPath = "C:\SQLData\${TargetDatabase}_log.ldf"
$query = "IF DB_ID(N'$TargetDatabase') IS NOT NULL BEGIN ALTER DATABASE [$TargetDatabase] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$TargetDatabase]; END; RESTORE DATABASE [$TargetDatabase] FROM DISK=N'$BackupFile' WITH MOVE N'$dataLogical' TO N'$dataPath', MOVE N'$logLogical' TO N'$logPath', RECOVERY, CHECKSUM; DBCC CHECKDB(N'$TargetDatabase') WITH NO_INFOMSGS;"
& sqlcmd -S $server -U $config.DB_USER -P $config.DB_PASSWORD -b -Q $query
if ($LASTEXITCODE -ne 0) { throw 'La restauracion de prueba fallo.' }
Write-Host "Restauracion y DBCC CHECKDB correctos en $TargetDatabase"
