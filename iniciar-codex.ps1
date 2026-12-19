#requires -Version 7.0
[CmdletBinding()]
param([switch]$SinConstruir)

$ErrorActionPreference = 'Stop'
$raizRag = $PSScriptRoot
$datosCodex = Join-Path $raizRag 'datos-locales/codex'
$rutaToken = Join-Path $datosCodex 'token'
$tokenAnterior = $env:RAG_CODEX_TOKEN

function Esperar-Servicio([string]$Direccion, [int]$Segundos = 180) {
    $limite = (Get-Date).AddSeconds($Segundos)
    while ((Get-Date) -lt $limite) {
        try { return Invoke-RestMethod -Uri $Direccion -TimeoutSec 3 }
        catch { Start-Sleep -Seconds 2 }
    }
    throw "No respondió $Direccion. Revisá docker compose logs o datos-locales/codex."
}

Push-Location $raizRag
try {
    $pythonCodex = (Get-Command python -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
    $cliCodex = Get-Command codex -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cliCodex) { $rutaCodex = $cliCodex.Source }
    elseif ($env:CODEX_RUTA) { $rutaCodex = $env:CODEX_RUTA }
    else {
        $paqueteCodex = Get-AppxPackage OpenAI.Codex | Sort-Object Version -Descending | Select-Object -First 1
        if (-not $paqueteCodex) { throw 'No se encontró Codex. Abrí Codex e iniciá sesión con ChatGPT.' }
        $rutaCodex = Join-Path $paqueteCodex.InstallLocation 'app/resources/codex.exe'
    }
    New-Item -ItemType Directory -Path $datosCodex -Force | Out-Null
    if (-not (Test-Path -LiteralPath $rutaToken)) {
        $bytesToken = [Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
        $nuevoToken = [Convert]::ToHexString($bytesToken).ToLowerInvariant()
        [IO.File]::WriteAllText($rutaToken, $nuevoToken, [Text.UTF8Encoding]::new($false))
    }
    $env:RAG_CODEX_TOKEN = [IO.File]::ReadAllText($rutaToken).Trim()
    $saludCodex = $null
    try { $saludCodex = Invoke-RestMethod -Uri 'http://127.0.0.1:11435/salud' -TimeoutSec 2 } catch { }
    if ($saludCodex -and $saludCodex.servicio -ne 'rag-mma-codex') {
        throw 'El puerto 11435 está ocupado por otro servicio.'
    }
    if (-not $saludCodex) {
        $servicioCodex = Join-Path $raizRag 'backend/rag/servicios/servicio-codex/codex_local.py'
        $argumentosCodex = @('-u', "`"$servicioCodex`"", '--ruta-codex', "`"$rutaCodex`"",
            '--token-file', "`"$rutaToken`"", '--archivo-estado', "`"$(Join-Path $datosCodex 'estado.json')`"")
        Start-Process -FilePath $pythonCodex -ArgumentList $argumentosCodex -WorkingDirectory $raizRag `
            -WindowStyle Hidden -RedirectStandardOutput (Join-Path $datosCodex 'salida.log') `
            -RedirectStandardError (Join-Path $datosCodex 'error.log') | Out-Null
        Esperar-Servicio 'http://127.0.0.1:11435/salud' 40 | Out-Null
    }
    & docker info --format '{{.ServerVersion}}' *> $null
    if ($LASTEXITCODE -ne 0) {
        & docker desktop start
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo iniciar Docker Desktop.' }
    }
    $composeCodex = @('compose', '-f', 'docker-compose.yml', '-f', 'docker-compose.codex.yml')
    & docker @composeCodex config --quiet
    if ($LASTEXITCODE -ne 0) { throw 'La configuración Docker de Codex no es válida.' }
    $arranque = @('up', '-d')
    if (-not $SinConstruir) { $arranque += '--build' }
    & docker @composeCodex @arranque
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo arrancar el sistema. Revisá docker compose logs.' }
    Esperar-Servicio 'http://localhost:8080/actuator/health' | Out-Null
    Invoke-RestMethod -Uri 'http://localhost:8080/inicializar' -Method Post -TimeoutSec 60 | Out-Null
    Esperar-Servicio 'http://localhost:5173/api/informacion' | Out-Null
    Write-Host 'RAG con Codex y ChatGPT listo: http://localhost:5173'
    Write-Host 'Para detenerlo: .\detener-codex.ps1'
}
finally {
    [Environment]::SetEnvironmentVariable('RAG_CODEX_TOKEN', $tokenAnterior, 'Process')
    Pop-Location
}
