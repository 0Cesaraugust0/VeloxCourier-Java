[CmdletBinding()]
param([string]$WildFlyHome = 'C:\WildFly')
$cli = Join-Path $WildFlyHome 'bin\jboss-cli.bat'
if (-not (Test-Path -LiteralPath $cli)) { throw "WildFly no se encontro en $WildFlyHome" }
& $cli --connect ':shutdown'
