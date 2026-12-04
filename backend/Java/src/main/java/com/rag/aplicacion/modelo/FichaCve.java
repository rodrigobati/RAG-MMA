package com.rag.aplicacion.modelo;

import lombok.Getter;
import lombok.experimental.Accessors;

import java.util.Objects;

@Getter
@Accessors(fluent = true)
public class FichaCve {
    private String idDocumento;
    private String referencia;
    private DatosCve datos;

    public FichaCve(String idDocumento, String referencia, DatosCve datos) {
        this.idDocumento = Objects.requireNonNull(idDocumento);
        this.referencia = Objects.requireNonNull(referencia);
        this.datos = Objects.requireNonNull(datos);
    }
}
