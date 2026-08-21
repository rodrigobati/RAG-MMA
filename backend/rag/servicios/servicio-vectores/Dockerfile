FROM python:3.11-slim

WORKDIR /app

ENV PIP_DISABLE_PIP_VERSION_CHECK=1 \
    PIP_NO_CACHE_DIR=1 \
    TOKENIZERS_PARALLELISM=false

# curl se usa en el healthcheck del contenedor
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

# PyTorch se instala desde el indice oficial para CPU. De este modo la imagen no
# incorpora bibliotecas CUDA que el servicio no utiliza.
COPY requirements.txt .
RUN pip install --index-url https://download.pytorch.org/whl/cpu torch==2.5.1 \
    && pip install -r requirements.txt

# Pre-descargar el modelo para optimizar inicio
ARG MODEL_NAME=sentence-transformers/all-MiniLM-L6-v2
ENV MODEL_NAME=${MODEL_NAME}
RUN python -c "import os; from sentence_transformers import SentenceTransformer; SentenceTransformer(os.environ['MODEL_NAME'])"

# Copiar código
COPY servicio.py .

# Exponer puerto
EXPOSE 9000

# Ejecutar con Uvicorn
CMD ["uvicorn", "servicio:aplicacion", "--host", "0.0.0.0", "--port", "9000"]
