package com.rag.aplicacion.modelo;

import java.util.List;
import java.util.Objects;

public record AlcanceDocumental(Tipo tipo, List<String> ids) {
    public enum Tipo {
        SIN_RESTRICCION, SOLO_DOCUMENTOS, SIN_COINCIDENCIAS
    }

    public static final AlcanceDocumental SIN_RESTRICCION =
            new AlcanceDocumental(Tipo.SIN_RESTRICCION, List.of());
    public static final AlcanceDocumental SIN_COINCIDENCIAS =
            new AlcanceDocumental(Tipo.SIN_COINCIDENCIAS, List.of());

    public AlcanceDocumental {
        Objects.requireNonNull(tipo);
        ids = List.copyOf(ids);
        if ((tipo == Tipo.SOLO_DOCUMENTOS) != !ids.isEmpty()
                || ids.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Los IDs no corresponden al alcance documental");
        }
    }

    public static AlcanceDocumental soloDocumentos(List<String> ids) {
        return new AlcanceDocumental(Tipo.SOLO_DOCUMENTOS, ids);
    }
}
