[CmdletBinding()]
param(
    [string]$WildFlyHome = 'C:\WildFly',
    [string]$EnvFile,
    [int]$HttpPort = 3000,
    [switch]$SkipDeploy
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($EnvFile)) { $EnvFile = Join-Path $ProjectRoot '.env' }
$Cli = Join-Path $WildFlyHome 'bin\jboss-cli.bat'
$Standalone = Join-Path $WildFlyHome 'bin\standalone.bat'

function Read-DotEnv([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "No existe el archivo de entorno: $Path"
    }
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $Path) {
        if ($line -match '^\s*([^#=]+)=(.*)$') {
            $key = $matches[1].Trim()
            $value = $matches[2].Trim().Trim('"').Trim("'")
            $values[$key] = $value
        }
    }
    return $values
}

function Quote-Cli([string]$Value) {
    return '"' + $Value.Replace('\', '\\').Replace('"', '\"') + '"'
}

function New-UrlSafeSecret {
    $bytes = New-Object byte[] 32
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($bytes) } finally { $generator.Dispose() }
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

if (-not (Test-Path -LiteralPath $Cli) -or -not (Test-Path -LiteralPath $Standalone)) {
    throw "WildFly no se encontro en $WildFlyHome"
}

if ([string]::IsNullOrWhiteSpace($env:JAVA_HOME) -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $javaSettings = & cmd.exe /d /c "java -XshowSettings:properties -version 2>&1"
    $javaHomeLine = $javaSettings | Where-Object { $_ -match '^\s*java\.home\s*=' } | Select-Object -First 1
    if (-not $javaHomeLine) { throw 'No se pudo determinar JAVA_HOME desde la JVM instalada.' }
    $env:JAVA_HOME = ($javaHomeLine -split '=', 2)[1].Trim()
}

$config = Read-DotEnv $EnvFile
$envEncoding = [System.Text.UTF8Encoding]::new($false)
if (-not $config.ContainsKey('VELOX_TOKEN_SECRET') -or [string]::IsNullOrWhiteSpace($config['VELOX_TOKEN_SECRET'])) {
    $config['VELOX_TOKEN_SECRET'] = New-UrlSafeSecret
    [System.IO.File]::AppendAllText($EnvFile,
        [Environment]::NewLine + 'VELOX_TOKEN_SECRET=' + $config['VELOX_TOKEN_SECRET'] + [Environment]::NewLine,
        $envEncoding)
}
$required = 'DB_SERVER','DB_DATABASE','DB_USER','DB_PASSWORD'
foreach ($name in $required) {
    if (-not $config.ContainsKey($name) -or [string]::IsNullOrWhiteSpace($config[$name])) {
        throw "Falta $name en el archivo .env"
    }
}
$dbPort = if ($config['DB_PORT']) { [int]$config['DB_PORT'] } else { 1433 }

$moduleDirectory = Join-Path $WildFlyHome 'modules\com\microsoft\sqlserver\main'
New-Item -ItemType Directory -Path $moduleDirectory -Force | Out-Null
$driverJar = Join-Path $moduleDirectory 'mssql-jdbc.jar'
if (-not (Test-Path -LiteralPath $driverJar)) {
    & mvn -q org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy `
        '-Dartifact=com.microsoft.sqlserver:mssql-jdbc:12.8.1.jre11' `
        "-DoutputDirectory=$moduleDirectory" '-Dmdep.stripVersion=true'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo descargar el controlador JDBC de SQL Server.' }
}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'module.xml') -Destination (Join-Path $moduleDirectory 'module.xml') -Force

$managementReady = Get-NetTCPConnection -State Listen -LocalPort 9990 -ErrorAction SilentlyContinue
if (-not $managementReady) {
    Start-Process -FilePath $Standalone `
        -ArgumentList "-Djboss.http.port=$HttpPort", '-Djboss.https.port=8543', '-b=0.0.0.0', '-bmanagement=127.0.0.1' `
        -WorkingDirectory (Join-Path $WildFlyHome 'bin') -WindowStyle Hidden | Out-Null
    $ready = $false
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        Start-Sleep -Seconds 1
        $previousPreference = $ErrorActionPreference
        $ErrorActionPreference = 'SilentlyContinue'
        & $Cli --connect ':read-attribute(name=server-state)' 2>$null | Out-Null
        $cliExitCode = $LASTEXITCODE
        $ErrorActionPreference = $previousPreference
        if ($cliExitCode -eq 0) { $ready = $true; break }
    }
    if (-not $ready) { throw 'WildFly no habilito la consola de administracion dentro del tiempo esperado.' }
}

$connectionUrl = "jdbc:sqlserver://$($config['DB_SERVER']):$dbPort;databaseName=$($config['DB_DATABASE']);encrypt=true;trustServerCertificate=true;loginTimeout=5"
$commands = @(
    'connect',
    'if (outcome != success) of /subsystem=datasources/jdbc-driver=sqlserver:read-resource',
    '/subsystem=datasources/jdbc-driver=sqlserver:add(driver-name=sqlserver,driver-module-name=com.microsoft.sqlserver,driver-class-name=com.microsoft.sqlserver.jdbc.SQLServerDriver,driver-xa-datasource-class-name=com.microsoft.sqlserver.jdbc.SQLServerXADataSource)',
    'end-if',
    'if (outcome != success) of /system-property=velox.token.secret:read-resource',
    "/system-property=velox.token.secret:add(value=$(Quote-Cli $config['VELOX_TOKEN_SECRET']))",
    'else',
    "/system-property=velox.token.secret:write-attribute(name=value,value=$(Quote-Cli $config['VELOX_TOKEN_SECRET']))",
    'end-if',
    'if (outcome != success) of /subsystem=datasources/data-source=VeloxDS:read-resource',
    "/subsystem=datasources/data-source=VeloxDS:add(jndi-name=java:/jdbc/VeloxDS,driver-name=sqlserver,connection-url=$(Quote-Cli $connectionUrl),user-name=$(Quote-Cli $config['DB_USER']),password=$(Quote-Cli $config['DB_PASSWORD']),min-pool-size=2,max-pool-size=20,validate-on-match=true,background-validation=false,enabled=true)",
    'else',
    "/subsystem=datasources/data-source=VeloxDS:write-attribute(name=connection-url,value=$(Quote-Cli $connectionUrl))",
    "/subsystem=datasources/data-source=VeloxDS:write-attribute(name=user-name,value=$(Quote-Cli $config['DB_USER']))",
    "/subsystem=datasources/data-source=VeloxDS:write-attribute(name=password,value=$(Quote-Cli $config['DB_PASSWORD']))",
    '/subsystem=datasources/data-source=VeloxDS:write-attribute(name=enabled,value=true)',
    'end-if',
    '/subsystem=datasources/data-source=VeloxDS:test-connection-in-pool'
)

$tempCli = Join-Path $env:TEMP ("velox-wildfly-" + [guid]::NewGuid().ToString('N') + '.cli')
try {
    [System.IO.File]::WriteAllLines($tempCli, $commands, [System.Text.UTF8Encoding]::new($false))
    $previousPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    $result = & $Cli --file=$tempCli 2>&1
    $cliExitCode = $LASTEXITCODE
    $ErrorActionPreference = $previousPreference
    if ($cliExitCode -ne 0 -or ($result -join "`n") -match '"outcome"\s*=>\s*"failed"|failure-description') {
        $diagnostic = ($result -join "`n")
        foreach ($secret in @($config['DB_PASSWORD'], $config['DB_USER'], $config['VELOX_TOKEN_SECRET'])) {
            if (-not [string]::IsNullOrWhiteSpace($secret)) { $diagnostic = $diagnostic.Replace($secret, '***') }
        }
        throw "No se pudo configurar VeloxDS: $diagnostic"
    }
} finally {
    Remove-Item -LiteralPath $tempCli -Force -ErrorAction SilentlyContinue
}

if (-not $SkipDeploy) {
    $war = Join-Path $ProjectRoot 'target\velox-courier.war'
    if (-not (Test-Path -LiteralPath $war)) { throw "No existe $war. Ejecuta mvn package antes del despliegue." }
    $previousPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & $Cli --connect "deploy $war --force"
    $cliExitCode = $LASTEXITCODE
    $ErrorActionPreference = $previousPreference
    if ($cliExitCode -ne 0) { throw 'El despliegue del WAR no se completo.' }
}

Write-Host "Velox Courier Jakarta EE listo en http://localhost:$HttpPort/index.html"
Write-Host "Salud: http://localhost:$HttpPort/api/health/live"
