package com.rag.aplicacion.modelo;

import lombok.Getter;
import lombok.experimental.Accessors;
import java.util.List;

@Getter
@Accessors(fluent = true)
public class ResultadoConsultaEstructurada {
    private String respuesta;
    private List<String> idsDocumentos;
    private boolean interpretada;

    public ResultadoConsultaEstructurada(String respuesta, List<String> idsDocumentos, boolean interpretada) {
        this.respuesta = respuesta;
        this.idsDocumentos = List.copyOf(idsDocumentos);
        this.interpretada = interpretada;
    }
}
