package com.rag.aplicacion.modelo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PruebaDocumentoFuente {

    @Test
    void conservaElContenidoYLaProcedenciaSinAlterarlos() {
        DocumentoFuente documento = new DocumentoFuente(
                "identificador-externo", "  contenido con formato\n", "fuente:referencia");

        assertEquals("identificador-externo", documento.identificador());
        assertEquals("  contenido con formato\n", documento.contenido());
        assertEquals("fuente:referencia", documento.referencia());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n\t"})
    void requiereContenidoEIdentificacionDeSuOrigen(String datoInvalido) {
        assertThrows(IllegalArgumentException.class,
                () -> new DocumentoFuente(datoInvalido, "contenido", "referencia"));
        assertThrows(IllegalArgumentException.class,
                () -> new DocumentoFuente("id", datoInvalido, "referencia"));
        assertThrows(IllegalArgumentException.class,
                () -> new DocumentoFuente("id", "contenido", datoInvalido));
    }
}
