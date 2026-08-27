package com.rag.aplicacion.modelo;

import com.rag.dto.Cita;

import java.util.List;

public record ResultadoValidacionDocumental(
        String respuesta,
        List<Cita> citas,
        boolean verificable) {

    public ResultadoValidacionDocumental {
        respuesta = respuesta == null ? "" : respuesta.trim();
        citas = citas == null ? List.of() : List.copyOf(citas);
    }

    public static ResultadoValidacionDocumental noVerificable() {
        return new ResultadoValidacionDocumental("", List.of(), false);
    }
}
