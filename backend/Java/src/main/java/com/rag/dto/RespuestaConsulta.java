package com.rag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.rag.aplicacion.modelo.TipoConsulta;

import java.util.List;

public record RespuestaConsulta(
        String respuesta,
        List<Cita> citas,
        @JsonInclude(JsonInclude.Include.NON_NULL) RecuperacionConsulta recuperacion,
        @JsonInclude(JsonInclude.Include.NON_NULL) TipoConsulta tipoConsulta) {

    public RespuestaConsulta(String respuesta, List<Cita> citas, RecuperacionConsulta recuperacion) {
        this(respuesta, citas, recuperacion, null);
    }

    public RespuestaConsulta(String respuesta, List<Cita> citas) {
        this(respuesta, citas, null, null);
    }

    public RespuestaConsulta {
        citas = citas == null ? List.of() : List.copyOf(citas);
    }
}
