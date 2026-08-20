package com.rag.aplicacion.modelo;

public record ParametrosIngesta(
        int tamanioLote,
        int tamanioFragmento,
        int solapamiento) {

    public ParametrosIngesta {
        if (tamanioLote <= 0) {
            throw new IllegalArgumentException(
                    "tamanioLote debe ser mayor a cero");
        }
        if (tamanioFragmento <= 0) {
            throw new IllegalArgumentException(
                    "tamanioFragmento debe ser mayor a cero");
        }
        if (solapamiento < 0 || solapamiento >= tamanioFragmento) {
            throw new IllegalArgumentException(
                    "solapamiento debe estar entre cero y tamanioFragmento - 1");
        }
    }
}
