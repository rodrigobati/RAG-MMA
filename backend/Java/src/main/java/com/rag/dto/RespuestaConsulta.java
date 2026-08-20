package com.rag.dto;

import java.util.List;

public record RespuestaConsulta(String respuesta, List<Cita> citas) {
    public RespuestaConsulta {
        citas = citas == null ? List.of() : List.copyOf(citas);
    }
}
