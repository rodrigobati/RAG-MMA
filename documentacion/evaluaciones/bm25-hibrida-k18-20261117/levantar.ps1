$ErrorActionPreference = 'Stop'
$raizProyecto = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$rutaJar = Join-Path $raizProyecto 'backend/Java/target/java-api-0.0.1-SNAPSHOT.jar'
$rutaClases = Join-Path $raizProyecto 'backend/Java/target/bm25-hibrida-k18-20261117/clases'
$rutaEntorno = Join-Path $raizProyecto '.env.gemini'

foreach ($prueba in @(
    @{ Carpeta = 'bm25'; Modo = 'LEXICA'; Puerto = 8081 },
    @{ Carpeta = 'hibrida'; Modo = 'HIBRIDA'; Puerto = 8082 }
)) {
    $capturas = Join-Path $PSScriptRoot ($prueba.Carpeta + '/capturas')
    if (Get-ChildItem -LiteralPath $capturas -File) {
        throw "La carpeta de capturas ya contiene evidencia: $capturas"
    }
    $nombreContenedor = 'rag-mma-' + $prueba.Carpeta + '-k18-20261117'
    $argumentos = @(
        'run', '-d', '--pull', 'never', '--name', $nombreContenedor,
        '--network', 'rag-mma_rag-network', '-p', ('127.0.0.1:' + $prueba.Puerto + ':8080'),
        '--env-file', $rutaEntorno,
        '-e', 'RAG_PROVEEDOR_LLM=gemini', '-e', ('RAG_MODO_RECUPERACION=' + $prueba.Modo),
        '-e', 'QDRANT_HOST=http://qdrant:6333', '-e', 'QDRANT_COLECCION=docs_chunks',
        '-e', 'QDRANT_DIMENSIONES=384', '-e', 'QDRANT_DISTANCIA=Cosine', '-e', 'QDRANT_UMBRAL_PUNTUACION=0.2',
        '-e', 'URL_VECTORES=http://servicio-vectores:9000/generar-vectores',
        '-e', 'RAG_LIMITE_VECTORIAL=30', '-e', 'RAG_LIMITE_LEXICO=30', '-e', 'RAG_CONSTANTE_RRF=60',
        '-e', 'RAG_BM25_SATURACION=1.2', '-e', 'RAG_BM25_NORMALIZACION=0.75',
        '-e', 'RAG_TIEMPO_QDRANT_SEGUNDOS=10',
        '-e', 'SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/rag_fighters',
        '-e', 'SPRING_DATASOURCE_USERNAME=rag_user', '-e', 'SPRING_DATASOURCE_PASSWORD=rag_password',
        '-e', 'SPRING_JPA_HIBERNATE_DDL_AUTO=validate',
        '--mount', ('type=bind,src=' + $rutaJar + ',dst=/app/app.jar,readonly'),
        '--mount', ('type=bind,src=' + $rutaClases + ',dst=/app/registro,readonly'),
        '--mount', ('type=bind,src=' + $capturas + ',dst=/capturas'),
        '--entrypoint', 'java', 'rag-mma-java-api:latest',
        '-Dloader.main=RegistroRespuesta', '-Dloader.path=/app/registro',
        '-cp', '/app/app.jar', 'org.springframework.boot.loader.launch.PropertiesLauncher'
    )
    & docker @argumentos
    if ($LASTEXITCODE -ne 0) { throw "No se pudo iniciar $nombreContenedor" }
}
