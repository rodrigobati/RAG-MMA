package com.rag.aplicacion.modelo;

import java.util.Objects;

public record RespuestaGenerada(String contenido) {
    public RespuestaGenerada {
        contenido = Objects.requireNonNullElse(contenido, "");
    }
}
