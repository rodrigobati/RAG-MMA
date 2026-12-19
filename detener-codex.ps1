#requires -Version 7.0
$ErrorActionPreference = 'Stop'
$tokenAnterior = $env:RAG_CODEX_TOKEN
$rutaToken = Join-Path $PSScriptRoot 'datos-locales/codex/token'
Push-Location $PSScriptRoot
try {
    if (-not (Test-Path -LiteralPath $rutaToken)) { throw 'No hay un arranque de Codex registrado.' }
    $env:RAG_CODEX_TOKEN = [IO.File]::ReadAllText($rutaToken).Trim()
    & docker compose -f docker-compose.yml -f docker-compose.codex.yml stop frontend java-api servicio-vectores qdrant
    if ($LASTEXITCODE -ne 0) { throw 'No se pudieron detener los contenedores.' }
    try {
        Invoke-RestMethod -Uri 'http://127.0.0.1:11435/detener' -Method Post `
            -Headers @{ Authorization = "Bearer $env:RAG_CODEX_TOKEN" } -TimeoutSec 10 | Out-Null
    }
    catch { Write-Warning 'El servicio local de Codex ya estaba detenido o no respondió.' }
    Write-Host 'Sistema detenido. El corpus y el catálogo se conservan.'
}
finally {
    [Environment]::SetEnvironmentVariable('RAG_CODEX_TOKEN', $tokenAnterior, 'Process')
    Pop-Location
}
