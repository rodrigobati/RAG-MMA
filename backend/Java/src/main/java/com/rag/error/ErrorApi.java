package com.rag.error;

import java.time.Instant;

public record ErrorApi(
        Instant marcaTiempo,
        int estado,
        String error,
        String codigo,
        String mensaje,
        String ruta) {
}
