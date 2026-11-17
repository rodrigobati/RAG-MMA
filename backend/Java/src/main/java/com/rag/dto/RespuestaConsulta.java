package com.rag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

public record RespuestaConsulta(
        String respuesta,
        List<Cita> citas,
        @JsonInclude(JsonInclude.Include.NON_NULL) RecuperacionConsulta recuperacion) {

    public RespuestaConsulta(String respuesta, List<Cita> citas) {
        this(respuesta, citas, null);
    }

    public RespuestaConsulta {
        citas = citas == null ? List.of() : List.copyOf(citas);
    }
}
