FROM python:3.11-slim

WORKDIR /app

# curl se usa en el healthcheck del contenedor
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

# Instalar dependencias directamente
RUN pip install --no-cache-dir fastapi uvicorn sentence-transformers

# Pre-descargar el modelo para optimizar inicio
RUN python -c "from sentence_transformers import SentenceTransformer; SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2')"

# Copiar código
COPY servicio.py .

# Exponer puerto
EXPOSE 9000

# Ejecutar con Uvicorn
CMD ["uvicorn", "servicio:aplicacion", "--host", "0.0.0.0", "--port", "9000"]
