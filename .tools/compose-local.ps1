# Sobe, derruba ou mostra os logs do ambiente local (API + PostgreSQL).
#
# Uso:
#   .\.tools\compose-local.ps1 up
#   .\.tools\compose-local.ps1 down
#   .\.tools\compose-local.ps1 logs
#   .\.tools\compose-local.ps1 ps

param(
    [Parameter(Position = 0)]
    [ValidateSet('up', 'down', 'logs', 'ps', 'build')]
    [string]$Action = 'up'
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$compose = @('compose', '--env-file', 'config/values_dev.yaml', '--profile', 'dev')

switch ($Action) {
    'up' { & docker @compose 'up' '-d' '--build' }
    'build' { & docker @compose 'build' }
    'down' { & docker @compose 'down' }
    'logs' { & docker @compose 'logs' '-f' '--tail' '200' }
    'ps' { & docker @compose 'ps' }
}

exit $LASTEXITCODE
