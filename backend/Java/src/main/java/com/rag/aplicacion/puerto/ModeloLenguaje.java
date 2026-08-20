package com.rag.aplicacion.puerto;

import com.rag.aplicacion.modelo.RespuestaGenerada;

public interface ModeloLenguaje {
    RespuestaGenerada generarRespuesta(String instruccion) throws Exception;
}
