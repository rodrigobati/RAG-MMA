import os

from fastapi import FastAPI
from pydantic import BaseModel
from sentence_transformers import SentenceTransformer

aplicacion = FastAPI()
nombre_modelo = os.getenv(
    "MODEL_NAME",
    "sentence-transformers/all-MiniLM-L6-v2",
)
modelo = SentenceTransformer(nombre_modelo)


class SolicitudVectores(BaseModel):
    textos: list[str]


class RespuestaVectores(BaseModel):
    vectores: list[list[float]]


@aplicacion.post("/generar-vectores", response_model=RespuestaVectores)
def generar_vectores(solicitud: SolicitudVectores) -> RespuestaVectores:
    vectores = modelo.encode(
        solicitud.textos,
        normalize_embeddings=True,
    )
    return RespuestaVectores(vectores=vectores.tolist())
