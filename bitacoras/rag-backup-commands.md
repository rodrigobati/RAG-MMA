# Comandos seguros para inventario y respaldo del proyecto RAG

NOTA: Todos los comandos están preparados para ejecutarse en PowerShell. Reemplaza `<RAG_PROJECT_PATH>` por la ruta del proyecto, por ejemplo `C:\Users\pelud\OneDrive\Documentos\UNRN\Trabajo Final de Carrera\Implementacion`.

--

## Supuestos y recomendaciones previas

- Tener Docker Desktop arrancado si vas a inspeccionar/exportar volúmenes o contenedores.
- Crear una carpeta local para backups antes de ejecutar exportaciones: `.<backups>`.
- No ejecutar comandos destructivos (`docker rm -v`, `docker-compose down -v`, etc.) antes de verificar respaldos.

Ejemplo para crear carpeta de backups en el proyecto:

```powershell
cd "<RAG_PROJECT_PATH>"
New-Item -Path . -Name backups -ItemType Directory -Force
```

### Cómo usar este archivo

- Ejecuta los comandos marcados como "(solo lectura)" para inspección.
- Ejecuta los comandos marcados como "(backup/export)" para generar artefactos que guardarás fuera del sistema.

--

## 1) Versión de herramientas (chequeo, solo lectura)

```powershell
# Windows / PowerShell
Get-ComputerInfo | Select-Object WindowsProductName, WindowsVersion

# Git
git --version
git status --porcelain
git branch -vv
git remote -v

# Docker
docker --version
docker-compose --version

# Java / Maven
mvn -v
java -version

# Python
python --version
pip --version

# Node / npm
node --version
npm --version
```

--

## 2) Árbol del proyecto y archivos críticos (solo lectura)

```powershell
cd "<RAG_PROJECT_PATH>"
# Listado resumido (archivos importantes)
Get-ChildItem -Path . -Recurse -Force | Where-Object { $_.PSIsContainer -or $_.Name -match 'README.md|docker-compose.yml|requirements.txt|package.json|pom.xml|application.yml|Docs' } | Select-Object FullName

# Mostrar árbol (más legible)
ls -Recurse | Out-String -Width 4096 | Set-Content .\backups\project-tree.txt
```

Guarda `backups/project-tree.txt` junto con los demás respaldos.

--

## 3) Estado de Git y respaldo del repositorio (solo lectura + backup)

```powershell
cd "<RAG_PROJECT_PATH>"
# Archivo con estado actual (no destructivo)
git status --porcelain > .\backups\git-status.txt
git rev-parse --abbrev-ref HEAD > .\backups\git-branch.txt

# Crear un bundle del repo (backup completo del repositorio con historial)
git bundle create .\backups\repo.bundle --all

# Exportar configuración remota y ramas
git remote -v > .\backups\git-remotes.txt
git branch -vv > .\backups\git-branches.txt
```

--

## 4) Inventario de dependencias (solo lectura + backup)

Python (virtualenv/venv detectado en el repo):

```powershell
cd "<RAG_PROJECT_PATH>"
# Si usás venv dentro del proyecto
if (Test-Path .\venv) {
  .\venv\Scripts\Activate.ps1
  pip freeze > .\backups\pip-freeze.txt
  pip list --format=freeze > .\backups\pip-list.txt
  deactivate
} else {
  # fallback: listado global
  pip freeze > .\backups\pip-freeze-global.txt
}

# requirements.txt
Get-Content .\requirements.txt > .\backups\requirements.txt.copy

# Node/npm
cd "<RAG_PROJECT_PATH>\rag-front-end"
npm ls --prod --depth=0 > ..\..\backups\npm-deps.txt 2>$null
cp package.json ..\..\backups\package.json.copy
cp package-lock.json ..\..\backups\package-lock.json.copy

# Maven dependencies list (Java)
cd "<RAG_PROJECT_PATH>\Java"
mvn dependency:tree -Dscope=runtime > ..\backups\maven-deps.txt
```

--

## 5) Archivos de configuración y secretos (solo lectura)

Buscar archivos `.env` y variables en los manifiestos (NO mostrar valores):

```powershell
cd "<RAG_PROJECT_PATH>"
# Buscar ficheros .env
Get-ChildItem -Path . -Recurse -Force -Include '.env','.env*' | Select-Object FullName

# Extraer nombres de variables sensibles en docker-compose y application.yml (solo claves)
Select-String -Path .\docker-compose.yml -Pattern 'POSTGRES|PASSWORD|OLLAMA|QDRANT|EMBED|SPRING|DATABASE|DB|API_KEY|TOKEN' | Select-Object LineNumber,Line,Path > .\backups\sensitive-keys-docker-compose.txt
Select-String -Path .\Java\src\main\resources\application.yml -Pattern 'POSTGRES|PASSWORD|OLLAMA|QDRANT|EMBED|SPRING|DATABASE|DB|API_KEY|TOKEN' | Select-Object LineNumber,Line,Path > .\backups\sensitive-keys-application-yml.txt

# NOTA: Revisar manualmente .\backups\sensitive-keys-*.txt para ver las claves (valores no guardados).
```

--

## 6) Docker: inspección y respaldo de volúmenes (solo lectura + backup/export)

IMPORTANTE: Estos comandos asumen que Docker Desktop está corriendo. Si `docker` falla, arrancá Docker Desktop y volvé a intentar.

Inspección (solo lectura):

```powershell
docker ps -a --filter "name=rag-" --format "table {{.Names}}\t{{.Status}}\t{{.Image}}\t{{.Ports}}"
docker images --format "{{.Repository}}:{{.Tag}} {{.ID}}"
docker volume ls
docker volume inspect qdrant_storage
docker volume inspect ollama_data
docker volume inspect postgres_data
```

Backup/export de volúmenes (crea tar.gz dentro de `backups/`):

```powershell
cd "<RAG_PROJECT_PATH>"
# Asegurarse de que \backups existe
New-Item -ItemType Directory -Force -Path .\backups

# Volcar qdrant_storage
docker run --rm -v qdrant_storage:/data -v ${PWD}:/backup alpine sh -c "cd /data && tar -czf /backup/qdrant_storage.tar.gz ."  # (backup/export)

# Volcar ollama_data
docker run --rm -v ollama_data:/data -v ${PWD}:/backup alpine sh -c "cd /data && tar -czf /backup/ollama_data.tar.gz ."  # (backup/export)

# Volcar postgres_data
docker run --rm -v postgres_data:/data -v ${PWD}:/backup alpine sh -c "cd /data && tar -czf /backup/postgres_data.tar.gz ."  # (backup/export)

# Si los contenedores están corriendo, exportar archivo del contenedor (ej. exportar carpeta /root/.ollama)
docker cp rag-ollama:/root/.ollama .\backups\ollama_data_copy  # (backup/export)
```

Notas:

- `docker run --rm -v qdrant_storage:/data -v ${PWD}:/backup alpine ...` monta el volumen y crea un archivo .tar.gz dentro de `backups/`.
- Para Windows PowerShell, `${PWD}` se expande a la ruta actual; verifica permisos y espacios en la ruta.

--

## 7) Backup de PostgreSQL (si corre en Docker) (backup/export)

```powershell
# Dump SQL usando pg_dump dentro del contenedor y redirigir al host
cd "<RAG_PROJECT_PATH>"
(New-Item -ItemType Directory -Force -Path .\backups) | Out-Null

# Método 1: usando docker exec y salida redirigida
docker exec -i rag-postgres pg_dump -U rag_user rag_fighters | Out-File -Encoding ascii .\backups\rag_fighters.sql  # (backup/export)

# Método 2: crear dump dentro del contenedor y docker cp al host
docker exec rag-postgres sh -c "pg_dump -U rag_user rag_fighters -F c -f /tmp/rag_fighters.dump"
docker cp rag-postgres:/tmp/rag_fighters.dump .\backups\rag_fighters.dump  # (backup/export)
```

--

## 8) Backup del corpus de documentos (backup/export)

```powershell
cd "<RAG_PROJECT_PATH>"
# Respaldar la carpeta Docs completa
Compress-Archive -Path .\Docs\* -DestinationPath .\backups\Docs.zip -Force  # (backup/export)

# Respaldar cualquier carpeta con PDFs detectados
Get-ChildItem -Path . -Recurse -Include *.pdf | ForEach-Object { $_.FullName } | Out-File .\backups\pdf-list.txt

# Copiar también README y scripts críticos
Copy-Item .\docker-compose.yml .\backups\docker-compose.yml.copy -Force
Copy-Item .\README.md .\backups\README.md.copy -Force
Copy-Item .\test-rag.ps1 .\backups\test-rag.ps1.copy -Force
```

--

## 9) Backup del servicio de embeddings (código + modelo)

```powershell
cd "<RAG_PROJECT_PATH>\rag\services\embed-svc"
# Copiar código
Copy-Item -Path .\* -Destination "<RAG_PROJECT_PATH>\backups\embed-svc" -Recurse -Force

# El modelo de sentence-transformers se descarga normalmente al cache de pip (no en repo).
# Para reproducibilidad: guardar `requirements.txt` (ya incluido) y archivo con nombre del modelo
"sentence-transformers/all-MiniLM-L6-v2" | Out-File "<RAG_PROJECT_PATH>\backups\embed-model.txt"
```

--

## 10) Checksums y verificación rápida de backups (solo lectura)

```powershell
cd "<RAG_PROJECT_PATH>\backups"
Get-ChildItem -File | ForEach-Object { $_.Name + '  ' + ((Get-FileHash $_.FullName -Algorithm SHA256).Hash) } | Out-File .\checksums.sha256

# Mostrar tamaños
Get-ChildItem -File | Select-Object Name,Length | Out-File .\backup-sizes.txt
```

--

## 11) Puertos y servicios (solo lectura)

```powershell
# Servicios del proyecto y puertos conocidos
@(
  @{service='java-api'; port=8080},
  @{service='embed-service'; port=9000},
  @{service='qdrant'; port=6333},
  @{service='qdrant-grpc'; port=6334},
  @{service='ollama'; port=11434},
  @{service='postgres'; port=5432}
) | Format-Table

# Comprobar procesos que escuchan en esos puertos (si están en la máquina)
Get-NetTCPConnection -LocalPort 8080,9000,6333,6334,11434,5432 -ErrorAction SilentlyContinue | Select-Object LocalAddress,LocalPort,State,OwningProcess | Out-File .\backups\ports-list.txt
```

--

## 12) Validaciones finales y checklist (manual)
