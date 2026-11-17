package com.rag.aplicacion.modelo;

import java.util.List;

public record ResultadoRecuperacion(
        ModoRecuperacion modo,
        TipoPuntuacion tipoPuntuacion,
        AlcanceDocumental alcance,
        List<FragmentoRecuperado> vectoriales,
        List<FragmentoRecuperado> lexicos,
        List<FragmentoRecuperado> seleccionados,
        int duplicados,
        Tiempos tiempos) {

    public ResultadoRecuperacion {
        vectoriales = List.copyOf(vectoriales);
        lexicos = List.copyOf(lexicos);
        seleccionados = List.copyOf(seleccionados);
    }

    public record Tiempos(long vectorizacionMs, long vectorialMs, long lexicoMs, long totalMs) {
    }
}
