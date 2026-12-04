package com.rag.aplicacion.modelo;

import lombok.Getter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/** Datos declarados por la fuente; no constituyen condiciones de aplicabilidad. */
@Getter
@Accessors(fluent = true)
public class DatosCve {
    private String identificador;
    private LocalDateTime publicacion;
    private LocalDateTime modificacion;

    public DatosCve(String identificador, LocalDateTime publicacion, LocalDateTime modificacion) {
        if (identificador == null || !identificador.matches("CVE-[0-9]{4}-[0-9]{4,}")) {
            throw new IllegalArgumentException("El identificador CVE es inválido");
        }
        this.identificador = identificador;
        this.publicacion = publicacion;
        this.modificacion = modificacion;
    }
}
