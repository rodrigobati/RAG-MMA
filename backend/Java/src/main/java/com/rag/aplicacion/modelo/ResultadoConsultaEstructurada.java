package com.rag.aplicacion.modelo;

import java.util.List;

public record ResultadoConsultaEstructurada(
        String respuesta,
        List<String> idsDocumentos,
        boolean interpretada) {

    public ResultadoConsultaEstructurada {
        idsDocumentos = List.copyOf(idsDocumentos);
    }
}
