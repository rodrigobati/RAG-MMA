package com.rag.dto;

import com.rag.aplicacion.modelo.ModoRecuperacion;

public record RecuperacionConsulta(
        ModoRecuperacion modo,
        boolean degradada) {
}
