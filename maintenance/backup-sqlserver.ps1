[CmdletBinding()]
param(
    [string]$EnvFile,
    [string]$BackupDirectory = 'C:\SQLBackups\VeloxCourier'
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($EnvFile)) { $EnvFile = Join-Path $ProjectRoot '.env' }
function Read-DotEnv([string]$Path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $Path) {
        if ($line -match '^\s*([^#=]+)=(.*)$') { $values[$matches[1].Trim()] = $matches[2].Trim().Trim('"').Trim("'") }
    }
    return $values
}

$config = Read-DotEnv $EnvFile
New-Item -ItemType Directory -Path $BackupDirectory -Force | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backupFile = Join-Path $BackupDirectory ("$($config.DB_DATABASE)-$stamp.bak")
$server = "$($config.DB_SERVER),$($config.DB_PORT)"
$query = "BACKUP DATABASE [$($config.DB_DATABASE)] TO DISK=N'$backupFile' WITH COPY_ONLY, CHECKSUM, COMPRESSION, INIT; RESTORE VERIFYONLY FROM DISK=N'$backupFile' WITH CHECKSUM;"
& sqlcmd -S $server -U $config.DB_USER -P $config.DB_PASSWORD -b -Q $query
if ($LASTEXITCODE -ne 0) { throw 'El respaldo o su verificacion fallaron.' }
Get-ChildItem -LiteralPath $BackupDirectory -Filter '*.bak' | Sort-Object LastWriteTime -Descending | Select-Object -Skip 14 | Remove-Item -Force
Write-Host "Respaldo verificado: $backupFile"
