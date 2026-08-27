package com.rag.aplicacion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.ResultadoValidacionDocumental;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.Cita;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaValidadorRespuestaDocumental {

    @Mock
    private ModeloLenguaje modeloLenguaje;

    private ValidadorRespuestaDocumental validador;

    @BeforeEach
    void preparar() {
        validador = new ValidadorRespuestaDocumental(
                new ObjectMapper(),
                modeloLenguaje);
    }

    @Test
    void conservaSoloLasAfirmacionesQueEstanRespaldadas() throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("""
                        {"resultados":[
                          {"id":"A1","respaldada":true},
                          {"id":"A2","respaldada":false}
                        ]}
                        """));

        ResultadoValidacionDocumental resultado = validador.validar(
                """
                Fortalezas:
                - Presiona de forma constante [C1].
                - Tiene una victoria inexistente [C2].
                """,
                citas());

        assertTrue(resultado.verificable());
        assertTrue(resultado.respuesta().contains("Presiona"));
        assertFalse(resultado.respuesta().contains("victoria inexistente"));
        assertEquals(List.of("C1"), resultado.citas().stream().map(Cita::id).toList());
    }

    @Test
    void admiteListasNumeradasReferenciasEnMinusculaYVariasCitas()
            throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("""
                        ```json
                        {"resultados":[{"id":"A1","respaldada":true}]}
                        ```
                        """));

        ResultadoValidacionDocumental resultado = validador.validar(
                "1. Combina los datos de ambas fuentes [c1][C2].",
                citas());

        assertTrue(resultado.verificable());
        assertEquals(2, resultado.citas().size());
        assertTrue(resultado.respuesta().startsWith("- Combina"));
    }

    @Test
    void conservaUnaAfirmacionTerminadaEnDosPuntosSiTieneCita()
            throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "{\"resultados\":[{\"id\":\"A1\",\"respaldada\":true}]}"));

        ResultadoValidacionDocumental resultado = validador.validar(
                "Dato respaldado [C1]:",
                citas());

        assertTrue(resultado.verificable());
    }

    @Test
    void descartaAfirmacionesSinCitaOConReferenciasDesconocidas()
            throws Exception {
        ResultadoValidacionDocumental resultado = validador.validar(
                """
                ## Análisis:
                Afirmación sin referencia.
                Otra afirmación [C9].
                """,
                citas());

        assertFalse(resultado.verificable());
        assertTrue(resultado.citas().isEmpty());
        verify(modeloLenguaje, never()).generarRespuesta(anyString());
    }

    @Test
    void noValidaUnaRespuestaOCitasAusentes() throws Exception {
        assertFalse(validador.validar(null, citas()).verificable());
        assertFalse(validador.validar("  ", citas()).verificable());
        assertFalse(validador.validar("Dato [C1].", null).verificable());
        assertFalse(validador.validar("Dato [C1].", List.of()).verificable());
        verify(modeloLenguaje, never()).generarRespuesta(anyString());
    }

    @Test
    void fallaDeFormaConservadoraAnteUnaValidacionMalformadaOUnError()
            throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("sin json"))
                .thenThrow(new IllegalStateException("modelo no disponible"));

        assertFalse(validador.validar("Dato [C1].", citas()).verificable());
        assertFalse(validador.validar("Dato [C1].", citas()).verificable());
    }

    @Test
    void rechazaUnaValidacionSinResultadosRespaldados() throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(
                        new RespuestaGenerada("{}"),
                        new RespuestaGenerada(
                                "{\"resultados\":[{\"id\":\"A1\",\"respaldada\":false}]}"));

        assertFalse(validador.validar("Dato [C1].", citas()).verificable());
        assertFalse(validador.validar("Dato [C1].", citas()).verificable());
    }

    @Test
    void ignoraIdentificadoresVaciosEnLaValidacion() throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("""
                        {"resultados":[
                          {"id":"","respaldada":true},
                          {"id":"A1","respaldada":true}
                        ]}
                        """));

        assertTrue(validador.validar("Dato [C1].", citas()).verificable());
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
                new Cita(
                        "C1", "doc:p1:f1", "p1", "doc", "doc.pdf",
                        1, 1, 0, 100, 0.9,
                        "El luchador presiona de forma constante."),
                new Cita(
                        "C2", "doc:p2:f1", "p2", "doc", "doc.pdf",
                        2, 1, 101, 200, 0.8,
                        "El perfil describe precisión en el golpeo."));
    }
}
