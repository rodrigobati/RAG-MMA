package com.rag.aplicacion.modelo;

import lombok.Builder;

@Builder
public record ClasificacionConsulta(
        TipoConsulta tipo,
        String razonamiento,
        Double confianza) {
}
