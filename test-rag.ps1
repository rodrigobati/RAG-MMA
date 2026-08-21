# Script de comprobación del sistema RAG

Write-Host "=== Comprobación del sistema RAG ===" -ForegroundColor Cyan

Write-Host "1. Estado de los contenedores" -ForegroundColor Yellow
docker compose ps

Write-Host "2. Estado de la API" -ForegroundColor Yellow
try {
    $respuesta = Invoke-RestMethod -Uri http://localhost:8080/actuator/health
    Write-Host "API disponible: $($respuesta.status)" -ForegroundColor Green
} catch {
    Write-Host "No se pudo consultar la API: $_" -ForegroundColor Red
}

Write-Host "3. Inicialización de Qdrant" -ForegroundColor Yellow
try {
    $respuesta = Invoke-WebRequest -Uri http://localhost:8080/inicializar -Method POST
    Write-Host "Colección inicializada: $($respuesta.Content)" -ForegroundColor Green
} catch {
    Write-Host "No se pudo inicializar la colección: $_" -ForegroundColor Red
}

Write-Host "4. Generación de vectores" -ForegroundColor Yellow
try {
    $cuerpo = @{ textos = @("Luchador de artes marciales mixtas") } | ConvertTo-Json
    $respuesta = Invoke-RestMethod `
        -Uri http://localhost:9000/generar-vectores `
        -Method POST `
        -Body $cuerpo `
        -ContentType "application/json"
    Write-Host "Dimensión del vector: $($respuesta.vectores[0].Count)" -ForegroundColor Green
} catch {
    Write-Host "No se pudo generar el vector: $_" -ForegroundColor Red
}

Write-Host "5. Modelos disponibles en Ollama" -ForegroundColor Yellow
docker compose exec -T ollama ollama list

Write-Host "6. Consulta sin exigir documentos cargados" -ForegroundColor Yellow
try {
    $cuerpo = @{
        pregunta = "¿Qué información contienen los perfiles disponibles?"
        k = 3
    } | ConvertTo-Json
    $respuesta = Invoke-RestMethod `
        -Uri http://localhost:8080/consultar `
        -Method POST `
        -Body $cuerpo `
        -ContentType "application/json; charset=utf-8"
    Write-Host $respuesta.respuesta -ForegroundColor White
    Write-Host "Citas devueltas: $($respuesta.citas.Count)" -ForegroundColor Gray
} catch {
    Write-Host "No se pudo realizar la consulta: $_" -ForegroundColor Red
}

Write-Host "7. Interfaz web" -ForegroundColor Yellow
try {
    $respuesta = Invoke-WebRequest -Uri http://localhost:5173
    Write-Host "Frontend disponible: HTTP $($respuesta.StatusCode)" -ForegroundColor Green
} catch {
    Write-Host "No se pudo consultar el frontend: $_" -ForegroundColor Red
}

Write-Host "=== Comprobación finalizada ===" -ForegroundColor Cyan
