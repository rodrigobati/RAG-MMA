package com.rag.aplicacion.modelo;

import java.util.Optional;

/** Contenido obtenido y referencia de origen; todavía no representa un documento indexado. */
public class DocumentoFuente {

    private String identificador;
    private String contenido;
    private String referencia;
    private DatosCve datosCve;

    public DocumentoFuente(String identificador, String contenido, String referencia) {
        this(identificador, contenido, referencia, null);
    }

    public DocumentoFuente(String identificador, String contenido, String referencia, DatosCve datosCve) {
        this.identificador = textoObligatorio(identificador, "identificador");
        this.contenido = textoObligatorio(contenido, "contenido");
        this.referencia = textoObligatorio(referencia, "referencia");
        if (datosCve != null && !identificador.equals(datosCve.identificador())) {
            throw new IllegalArgumentException("Los datos CVE no corresponden al documento");
        }
        this.datosCve = datosCve;
    }

    public Optional<DatosCve> datosCve() {
        return Optional.ofNullable(datosCve);
    }

    public String identificador() {
        return identificador;
    }

    public String contenido() {
        return contenido;
    }

    public String referencia() {
        return referencia;
    }

    private String textoObligatorio(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("El campo " + campo + " del documento es obligatorio");
        }
        return texto;
    }
}
