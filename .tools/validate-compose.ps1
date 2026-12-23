# Valida o docker-compose.yaml contra cada arquivo de valores.
# Nao sobe nada: apenas resolve as variaveis e imprime o resultado.
#
# As portas vazias em values_hml.yaml e values_prd.yaml sao preenchidas pelo Jenkins
# antes do deploy, entao aqui elas recebem os mesmos valores para a validacao.
#
# Uso: powershell -ExecutionPolicy Bypass -File .\.tools\validate-compose.ps1

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$targets = @(
    @{ File = 'config/values_dev.yaml'; Port = $null; DbPort = $null },
    @{ File = 'config/values_hml.yaml'; Port = '8081'; DbPort = '5433' },
    @{ File = 'config/values_prd.yaml'; Port = '8082'; DbPort = '5433' }
)

$failed = 0

foreach ($target in $targets) {
    Write-Host "== $($target.File)" -ForegroundColor Cyan

    $envFile = $target.File

    if ($target.Port) {
        $envFile = Join-Path $env:TEMP ("validate-" + [System.IO.Path]::GetFileName($target.File))

        (Get-Content $target.File) `
            -replace '^API_PORT:\s*$', "API_PORT: $($target.Port)" `
            -replace '^POSTGRES_HOST_PORT:\s*$', "POSTGRES_HOST_PORT: $($target.DbPort)" `
            -replace '^API_IMAGE:\s*$', 'API_IMAGE: finances-api:validate' `
            -replace '^JWT_KEYSTORE_HOST_PATH:\s*$', 'JWT_KEYSTORE_HOST_PATH: /srv/finances/keystore.jks' |
            Set-Content $envFile
    }

    & docker compose --env-file $envFile --profile dev config --quiet
    $code = $LASTEXITCODE

    if ($target.Port) {
        Remove-Item $envFile -Force -ErrorAction SilentlyContinue
    }

    if ($code -ne 0) {
        Write-Host "   FALHOU (exit $code)" -ForegroundColor Red
        $failed++
    }
    else {
        Write-Host '   OK' -ForegroundColor Green
    }
}

exit $failed
