$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../../../..')).Path
$salida = $PSScriptRoot
$base = Join-Path $repo 'backend/Java/target/prueba-cinco-perfiles-gemini-20261106-220201'
$solicitud = Get-Content (Join-Path $base 'suelo-solicitud.json') -Raw | ConvertFrom-Json
$pregunta = $solicitud.pregunta
$utf8 = [Text.UTF8Encoding]::new($false)
function Guardar($nombre, $valor) {
    [IO.File]::WriteAllText((Join-Path $salida $nombre), ($valor | ConvertTo-Json -Depth 40), $utf8)
}
function PostJson($url, $cuerpo) {
    $bytes = [Text.Encoding]::UTF8.GetBytes(($cuerpo | ConvertTo-Json -Depth 20 -Compress))
    Invoke-RestMethod $url -Method Post -ContentType 'application/json; charset=utf-8' -Body $bytes -TimeoutSec 60
}
function Etiqueta($p) {
    "$($p.payload.doc_id):p$($p.payload.page):f$($p.payload.chunk_index)"
}
function Ranking($puntos) {
    $n = 0
    foreach ($p in $puntos) {
        $n++
        [pscustomobject]@{posicion=$n;id=$p.id;fragmento=(Etiqueta $p);puntuacion=$p.score}
    }
}
$meta = Invoke-RestMethod 'http://127.0.0.1:6333/collections/docs_chunks'
$antes = PostJson 'http://127.0.0.1:6333/collections/docs_chunks/points/scroll' @{limit=100;with_payload=$true;with_vector=$true}
Guardar 'indice-antes.json' $antes
Guardar 'coleccion.json' $meta
$vectorRespuesta = PostJson 'http://127.0.0.1:9000/generar-vectores' @{textos=@($pregunta)}
Guardar 'vector-consulta.json' $vectorRespuesta
$vector = @($vectorRespuesta.vectores[0])
if ($vector.Count -ne 384) { throw 'Dimension inesperada del vector de consulta' }
$rVect = @{}
$rLex = @{}
foreach ($limite in @(6,30,55)) {
    $cv = @{query=$vector;limit=$limite;with_payload=$true;score_threshold=0.2}
    $cl = @{query=@{text=@{query=$pregunta;scoring=@{bm25=@{k=1.2;b=0.75}}}};limit=$limite;with_payload=$true;using='text'}
    Guardar "vectorial-$limite-solicitud.json" $cv
    Guardar "lexica-$limite-solicitud.json" $cl
    $rv = PostJson 'http://127.0.0.1:6333/collections/docs_chunks/points/query?timeout=10' $cv
    $rl = PostJson 'http://127.0.0.1:6333/collections/docs_chunks/points/query?timeout=10' $cl
    Guardar "vectorial-$limite-respuesta.json" $rv
    Guardar "lexica-$limite-respuesta.json" $rl
    $rVect[$limite] = @($rv.result.points)
    $rLex[$limite] = @($rl.result.points)
}
# Replica la acumulacion RRF de ServicioRecuperacionDocumental: ramas de 30,
# contribucion 1/(60 + posicion), desempate por UUID en orden ascendente.
$fusion = @{}
foreach ($rama in @(@{puntos=$rVect[30]},@{puntos=$rLex[30]})) {
    $i = 0
    $vistos = @{}
    foreach ($p in $rama.puntos) {
        $i++
        if ([string]::IsNullOrWhiteSpace($p.payload.text) -or $vistos.ContainsKey($p.id)) { continue }
        $vistos[$p.id] = $true
        if (-not $fusion.ContainsKey($p.id)) {
            $fusion[$p.id] = [pscustomobject]@{id=$p.id;payload=$p.payload;score=0.0}
        }
        $fusion[$p.id].score += 1.0/(60.0+$i)
    }
}
$rrf = @($fusion.Values | Sort-Object @{Expression='score';Descending=$true},@{Expression='id';Ascending=$true})
Guardar 'hibrida-rrf.json' @(Ranking $rrf)
$rankV = @(Ranking $rVect[55])
$rankL = @(Ranking $rLex[55])
$rankH = @(Ranking $rrf)
Guardar 'ranking-vectorial.json' $rankV
Guardar 'ranking-lexica.json' $rankL
$relevantes = @()
foreach ($f in @(1,3,4)) {
    $key = "sergei-pavlovich-perfil-tecnico-y-competitivo:p2:f$f"
    $v = @($rankV | Where-Object fragmento -eq $key)
    $l = @($rankL | Where-Object fragmento -eq $key)
    $h = @($rankH | Where-Object fragmento -eq $key)
    $relevantes += [pscustomobject]@{
        fragmento=$key
        vectorial=if($v.Count){$v[0].posicion}else{$null}
        coseno=if($v.Count){$v[0].puntuacion}else{$null}
        bm25=if($l.Count){$l[0].posicion}else{$null}
        scoreBm25=if($l.Count){$l[0].puntuacion}else{$null}
        hibrida=if($h.Count){$h[0].posicion}else{$null}
        scoreRrf=if($h.Count){$h[0].puntuacion}else{$null}
    }
}
$actuales = @{VECTORIAL=@($rVect[6]);LEXICA=@($rLex[6]);HIBRIDA=@($rrf | Select-Object -First 6)}
$comparaciones = @()
foreach ($modo in @('VECTORIAL','LEXICA','HIBRIDA')) {
    $guardado = Get-Content (Join-Path $base "suelo-$modo-intento1.json") -Raw | ConvertFrom-Json
    $idsAntes = @($guardado.citas.id_punto)
    $idsAhora = @($actuales[$modo].id)
    $comparaciones += [pscustomobject]@{modo=$modo;mismosSeisEnMismoOrden=(($idsAntes -join ',') -ceq ($idsAhora -join ','));anteriores=$idsAntes;actuales=$idsAhora}
}
$despues = PostJson 'http://127.0.0.1:6333/collections/docs_chunks/points/scroll' @{limit=100;with_payload=$true;with_vector=$true}
Guardar 'indice-despues.json' $despues
$indicesIdenticos = (($antes.result.points | ConvertTo-Json -Depth 30 -Compress) -ceq ($despues.result.points | ConvertTo-Json -Depth 30 -Compress))
$config = [pscustomobject]@{
    fecha=(Get-Date -Format o);pregunta=$pregunta;k=6;umbral=0.2;limiteVectorial=30;limiteLexico=30;constanteRrf=60
    bm25=@{k=1.2;b=0.75};filtro=$null;modeloVectorial='sentence-transformers/all-MiniLM-L6-v2'
    qdrant=(Invoke-RestMethod 'http://127.0.0.1:6333/').version;coleccion='docs_chunks';puntos=$meta.result.points_count
    git=(git -C $repo -c "safe.directory=$($repo.Replace('\','/'))" rev-parse HEAD)
    alcance='Consultas directas a Qdrant y servicio vectorial; RRF reproducido conforme al codigo Java. Sin clasificacion ni generacion.'
    contenidoIndiceIdenticoAntesYDespues=$indicesIdenticos
    archivosFuente=@($antes.result.points.payload.source_name | Sort-Object -Unique | ForEach-Object {Get-FileHash -LiteralPath (Join-Path $repo "documentos-rag/$_") -Algorithm SHA256 | Select-Object Path,Hash})
}
Guardar 'configuracion.json' $config
Guardar 'fragmentos-relevantes.json' $relevantes
Guardar 'comparacion-prueba-anterior.json' $comparaciones
$resumen = [pscustomobject]@{configuracion=$config;relevantes=$relevantes;comparaciones=$comparaciones;top6=@{vectorial=@(Ranking $actuales.VECTORIAL);lexica=@(Ranking $actuales.LEXICA);hibrida=@(Ranking $actuales.HIBRIDA)}}
Guardar 'resumen.json' $resumen
$resumen | ConvertTo-Json -Depth 10
