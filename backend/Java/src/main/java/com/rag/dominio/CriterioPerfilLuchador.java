package com.rag.dominio;

public class CriterioPerfilLuchador {
    private static final int CANTIDAD_MINIMA_SENALES = 2;

    public boolean seCumplePara(Luchador luchador) {
        if (luchador == null
                || luchador.nombre() == null
                || luchador.nombre().isBlank()) {
            return false;
        }

        int seniales = 0;
        seniales += tieneTexto(luchador.nacionalidad()) ? 1 : 0;
        seniales += luchador.categoriaPeso() != null ? 1 : 0;
        seniales += !luchador.estilosPelea().isEmpty() ? 1 : 0;
        seniales += luchador.guardia() != null ? 1 : 0;
        seniales += luchador.fechaNacimiento() != null ? 1 : 0;
        seniales += luchador.altura() != null || luchador.alcance() != null
                ? 1
                : 0;
        seniales += luchador.recordCombates().contieneResultados() ? 1 : 0;

        return seniales >= CANTIDAD_MINIMA_SENALES;
    }

    private boolean tieneTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
