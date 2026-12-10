package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ResultadoValidacionDocumental;
import com.rag.dto.Cita;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
                - Requiere el módulo habilitado [C1].
                - Requiere una versión no documentada [C9].
                Esta línea no tiene cita.
                """,
                citas());

        assertTrue(resultado.verificable());
        assertEquals("- Requiere el módulo habilitado. [C1]", resultado.respuesta());
        assertEquals(List.of("C1"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void omiteLineasVaciasSinPerderLasAfirmacionesConCitas() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "\nRequiere el módulo habilitado [C1].\n \t\nExiste una actualización [C2].\n",
                citas());

        assertTrue(resultado.verificable());
        assertEquals(
                "- Requiere el módulo habilitado. [C1]\n- Existe una actualización. [C2]",
                resultado.respuesta());
        assertEquals(List.of("C1", "C2"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void admiteIdsEnMinusculaVariasCitasYEliminaDuplicados() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "1. Documenta la condición y su mitigación [c1][C2][C2].",
                citas());

        assertTrue(resultado.verificable());
        assertEquals(
                "- Documenta la condición y su mitigación. [C1][C2]",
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
    void conservaLasDosPartesDeUnaRespuestaSobreServidor() {
        Cita aviso = cita(
                "C3",
                "El aviso exige una versión afectada del servidor. "
                        + "También requiere que el módulo esté habilitado.");
        ResultadoValidacionDocumental resultado = validador.validar(
                """
                La condición es utilizar una versión afectada [C3].
                Además requiere el módulo habilitado [C3].
                """,
                List.of(aviso));

        assertTrue(resultado.verificable());
        assertEquals(
                """
                - La condición es utilizar una versión afectada. [C3]
                - Además requiere el módulo habilitado. [C3]""",
                resultado.respuesta());
        assertEquals(List.of("C3"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void conservaLasLineasValidasCuandoOtroGrupoContieneUnaCitaDesconocida() {
        ResultadoValidacionDocumental resultado = validador.validar(
                "Comprobar la configuración [C1, C2].\n"
                        + "Aplicar un dato sin referencia disponible [C1, C9].\n"
                        + "Consultar el aviso [C2].", citas());

        assertEquals("- Comprobar la configuración. [C1][C2]\n- Consultar el aviso. [C2]",
                resultado.respuesta());
        assertEquals(List.of("C1", "C2"), resultado.citas().stream().map(Cita::id).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[C5, C25]", "[C5,C25]", "[c5, c25]", "[ C5 , C25 ]",
            "[C5, C25][C5]", "[C5][C25]", "[C5, C25, C5]"})
    void normalizaGruposConservandoAmbasCitasYEliminandoDuplicados(String referencias) {
        Cita primera = cita("C5", "Primer pasaje disponible.");
        Cita segunda = cita("C25", "Segundo pasaje disponible.");

        ResultadoValidacionDocumental resultado = validador.validar(
                "Aplicar las correcciones de PAN-OS necesarias " + referencias + ".",
                List.of(primera, segunda));

        assertTrue(resultado.verificable());
        assertEquals("- Aplicar las correcciones de PAN-OS necesarias. [C5][C25]", resultado.respuesta());
        assertEquals(List.of(primera, segunda), resultado.citas());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[C1, C9]", "[C9, C1]", "[C1][C2, C9]", "[C9, C1][C2]"})
    void descartaLaLineaSiCualquierReferenciaDelGrupoEsDesconocida(String referencias) {
        ResultadoValidacionDocumental resultado = validador.validar("Afirmación " + referencias + ".", citas());

        assertFalse(resultado.verificable());
        assertTrue(resultado.respuesta().isBlank());
        assertTrue(resultado.citas().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[C1, C2]", "[ C1 , C2 ]"})
    void unGrupoSinAfirmacionNoProduceUnaRespuesta(String referencias) {
        assertFalse(validador.validar(referencias, citas()).verificable());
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
                cita("C1", "El software presiona de forma constante."),
                cita("C2", "El aviso describe una mitigación del servidor."));
    }

    private Cita cita(String id, String texto) {
        return new Cita(
                id, "doc:p1:f1", "p1", "doc", "doc.pdf",
                1, 1, 0, 100, 0.9, texto);
    }
}
