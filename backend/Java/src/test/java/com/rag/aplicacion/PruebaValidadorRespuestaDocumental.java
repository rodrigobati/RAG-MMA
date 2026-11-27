package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ResultadoValidacionDocumental;
import com.rag.dto.Cita;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PruebaValidadorRespuestaDocumental {

    private ValidadorRespuestaDocumental validador;

    @BeforeEach
    void preparar() {
        validador = new ValidadorRespuestaDocumental();
    }

    @Test
    void conservaSoloLineasConCitasDisponibles() {
        ResultadoValidacionDocumental resultado = validador.validar(
                """
                Respuesta:
                - Presiona de forma constante [C1].
                - Tiene una victoria inexistente [C9].
                Esta línea no tiene cita.
                """,
                citas());

        assertTrue(resultado.verificable());
        assertEquals("- Presiona de forma constante. [C1]", resultado.respuesta());
        assertEquals(List.of("C1"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void omiteLineasVaciasSinPerderLasAfirmacionesConCitas() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "\nPresiona de forma constante [C1].\n \t\nTiene precisión [C2].\n",
                citas());

        assertTrue(resultado.verificable());
        assertEquals(
                "- Presiona de forma constante. [C1]\n- Tiene precisión. [C2]",
                resultado.respuesta());
        assertEquals(List.of("C1", "C2"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void admiteIdsEnMinusculaVariasCitasYEliminaDuplicados() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "1. Combina presión y precisión [c1][C2][C2].",
                citas());

        assertTrue(resultado.verificable());
        assertEquals(
                "- Combina presión y precisión. [C1][C2]",
                resultado.respuesta());
        assertEquals(2, resultado.citas().size());
    }

    @Test
    void descartaLaLineaCompletaSiIncluyeUnaCitaDesconocida() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "Dato respaldado de forma ambigua [C1][C9].",
                citas());

        assertFalse(resultado.verificable());
        assertTrue(resultado.citas().isEmpty());
    }

    @Test
    void rechazaRespuestasSinTextoUtilOCitas() {
        assertFalse(validador.validar("Respuesta sin citas.", citas()).verificable());
        assertFalse(validador.validar("[C1]", citas()).verificable());
        assertFalse(validador.validar(null, citas()).verificable());
        assertFalse(validador.validar("  ", citas()).verificable());
        assertFalse(validador.validar("Dato [C1].", null).verificable());
        assertFalse(validador.validar("Dato [C1].", List.of()).verificable());
    }

    @Test
    void ignoraCitasDisponiblesSinIdentificador() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "Dato [C3].",
                List.of(cita(null, "Texto"), cita(" ", "Texto")));

        assertFalse(resultado.verificable());
    }

    @Test
    void conservaLasDosPartesDeUnaRespuestaSobreTopuria() {
        Cita topuria = cita(
                "C3",
                "La principal fortaleza de Topuria es castigar errores mínimos. "
                        + "Aprovecha errores de distancia o postura para hacerlo.");
        ResultadoValidacionDocumental resultado = validador.validar(
                """
                La principal fortaleza es castigar errores mínimos [C3].
                La utiliza aprovechando errores de distancia o postura [C3].
                """,
                List.of(topuria));

        assertTrue(resultado.verificable());
        assertEquals(
                """
                - La principal fortaleza es castigar errores mínimos. [C3]
                - La utiliza aprovechando errores de distancia o postura. [C3]""",
                resultado.respuesta());
        assertEquals(List.of("C3"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void normalizaValoresNulosDelResultado() {
        ResultadoValidacionDocumental resultado =
                new ResultadoValidacionDocumental(null, null, false);

        assertEquals("", resultado.respuesta());
        assertTrue(resultado.citas().isEmpty());
        assertFalse(resultado.verificable());
    }

    private List<Cita> citas() {
        return List.of(
                cita("C1", "El luchador presiona de forma constante."),
                cita("C2", "El perfil describe precisión en el golpeo."));
    }

    private Cita cita(String id, String texto) {
        return new Cita(
                id, "doc:p1:f1", "p1", "doc", "doc.pdf",
                1, 1, 0, 100, 0.9, texto);
    }
}
