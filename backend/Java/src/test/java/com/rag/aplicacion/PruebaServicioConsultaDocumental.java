package com.rag.aplicacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.RespuestaConsulta;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioConsultaDocumental {

    private static final String RESPUESTA_INSUFICIENTE =
            "No hay información suficiente en los documentos proporcionados.";
    private static final String CONDICION_REQUERIDA =
            "El aviso describe una vulnerabilidad del servidor "
                    + "cuando el módulo está habilitado.";
    private static final String MITIGACION_RECOMENDADA =
            "La mitigación recomendada consiste en deshabilitar el módulo "
                    + "y actualizar el servidor a una versión corregida.";

    @Mock
    private GeneradorVectores generadorVectores;
    @Mock
    private AlmacenDocumental almacenDocumental;
    @Mock
    private ModeloLenguaje modeloLenguaje;
    private ServicioConsultaDocumental servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioConsultaDocumental(
                new ServicioRecuperacionDocumental(generadorVectores, almacenDocumental,
                        ModoRecuperacion.VECTORIAL, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60),
                modeloLenguaje,
                new ValidadorRespuestaDocumental());
    }

    @Test
    void generaUnaRespuestaYConservaSolamenteLasCitasRecuperadas()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "La mitigación consiste en deshabilitar el módulo y "
                                + "actualizar el servidor [C2]."));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Qué mitigación recomienda el aviso?",
                3);

        assertEquals(
                "- La mitigación consiste en deshabilitar el módulo y "
                        + "actualizar el servidor. [C2]",
                respuesta.respuesta());
        assertEquals(1, respuesta.citas().size());
        assertEquals("C2", respuesta.citas().get(0).id());

        ArgumentCaptor<String> instruccion = ArgumentCaptor.forClass(String.class);
        verify(modeloLenguaje, times(1))
                .generarRespuesta(instruccion.capture());
        assertTrue(instruccion.getValue().contains(
                "Pregunta: ¿Qué mitigación recomienda el aviso?"));
        assertTrue(instruccion.getValue().contains(CONDICION_REQUERIDA));
        assertTrue(instruccion.getValue().contains(MITIGACION_RECOMENDADA));
        assertTrue(instruccion.getValue().contains("[C1] Documento: aviso.pdf"));
        assertTrue(instruccion.getValue().contains("[C2] Documento: aviso.pdf"));
        assertTrue(instruccion.getValue().contains("\"" + RESPUESTA_INSUFICIENTE + "\""));
        assertFalse(instruccion.getValue().contains("\"afirmaciones\""));
    }

    @Test
    void conservaUnaSolaGeneracionConLaPreguntaOriginalYLosTresAspectosDeOrientacion() throws Exception {
        String pregunta = "¿Qué comprobar y qué recaudos tomar ante CVE-2099-12345?";
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString())).thenReturn(new RespuestaGenerada(
                "Qué comprobar: El módulo debe estar habilitado [C1].\n"
                        + "Qué recaudos tomar: Actualizar o deshabilitar el módulo [C2]."));

        var respuesta = servicio.consultar(pregunta, 3);

        ArgumentCaptor<String> instruccion = ArgumentCaptor.forClass(String.class);
        verify(modeloLenguaje, times(1)).generarRespuesta(instruccion.capture());
        assertTrue(instruccion.getValue().contains("Pregunta: " + pregunta));
        assertTrue(instruccion.getValue().contains("Qué ocurre:"));
        assertTrue(instruccion.getValue().contains("Qué comprobar:"));
        assertTrue(instruccion.getValue().contains("Qué recaudos tomar:"));
        assertTrue(instruccion.getValue().contains("autenticación y los privilegios"));
        assertTrue(instruccion.getValue().contains("no afirmes conocer su equipo"));
        assertTrue(instruccion.getValue().contains("sin completar el dato con conocimiento externo"));
        assertTrue(instruccion.getValue().contains("otros hotfixes corregidos"));
        assertTrue(instruccion.getValue().contains("actualizar aun cuando se aplicaron mitigaciones"));
        assertTrue(instruccion.getValue().contains("resultado esperado y cómo interpretarlo"));
        assertEquals(List.of("C1", "C2"), respuesta.citas().stream().map(c -> c.id()).toList());
    }

    @Test
    void conservaLaAbstencionDelModeloAunqueExistanFragmentos()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "No hay información suficiente en los documentos proporcionados."));
        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cuáles son las condiciones necesarias?",
                3);

        assertEquals(
                "No hay información suficiente en los documentos proporcionados.",
                respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n ", "\t", "\r\n"})
    void reconoceLaAbstencionConEspaciosExteriores(String espacio) throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(espacio + RESPUESTA_INSUFICIENTE + espacio));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals(RESPUESTA_INSUFICIENTE, respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void conservaLaAbstencionYElModoDeRecuperacion(ModoRecuperacion modo) throws Exception {
        var servicioPorModo = new ServicioConsultaDocumental(
                new ServicioRecuperacionDocumental(generadorVectores, almacenDocumental,
                        modo, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60),
                modeloLenguaje, new ValidadorRespuestaDocumental());
        int limite = modo == ModoRecuperacion.HIBRIDA ? 30 : 2;
        if (modo != ModoRecuperacion.LEXICA) {
            prepararRecuperacion(List.of(), fragmentosRecuperados(), limite);
        }
        if (modo != ModoRecuperacion.VECTORIAL) {
            when(almacenDocumental.buscarLexico("pregunta", limite, List.of()))
                    .thenReturn(fragmentosRecuperados());
        }
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(RESPUESTA_INSUFICIENTE));

        RespuestaConsulta respuesta = servicioPorModo.consultar("pregunta", 2);

        assertEquals(RESPUESTA_INSUFICIENTE, respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        assertEquals(modo, respuesta.recuperacion().modo());
        assertFalse(respuesta.recuperacion().degradada());
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @Test
    void validaLosDatosCitadosCuandoLaAbstencionEsSoloUnaParteDelTexto() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(RESPUESTA_INSUFICIENTE
                        + "\nEl aviso recomienda actualizar el servidor [C2]."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals("- El aviso recomienda actualizar el servidor. [C2]", respuesta.respuesta());
        assertEquals(List.of("C2"), respuesta.citas().stream().map(cita -> cita.id()).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "El módulo debe estar habilitado.",
            "El módulo debe estar habilitado [C9]."
    })
    void noAceptaDatosSinReferenciasValidasPorAcompanarLaAbstencion(String dato) throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(RESPUESTA_INSUFICIENTE + "\n" + dato));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertTrue(respuesta.respuesta().startsWith("No se pudo generar una síntesis"));
        assertEquals(2, respuesta.citas().size());
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"No hay información suficiente en los documentos proporcionados.\"",
            "- No hay información suficiente en los documentos proporcionados.",
            "No hay información suficiente en los documentos proporcionados",
            "No hay  información suficiente en los documentos proporcionados."
    })
    void noTrataComoAbstencionLiteralLasVariantesNoAdmitidas(String texto) throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(texto));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        assertEquals(2, respuesta.citas().size());
    }

    @Test
    void devuelvePasajesSiLaGeneracionNoProduceAfirmacionesVerificables() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("El módulo debe estar habilitado."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        assertEquals(2, respuesta.citas().size());
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @Test
    void conservaLaAbstencionSinAmpliarElAlcanceDocumental() throws Exception {
        List<String> idsPermitidos = List.of("aviso");
        prepararRecuperacion(idsPermitidos, fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(RESPUESTA_INSUFICIENTE));

        RespuestaConsulta respuesta = servicio.consultar(
                "pregunta", 3, AlcanceDocumental.soloDocumentos(idsPermitidos));

        assertEquals(RESPUESTA_INSUFICIENTE, respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        verify(almacenDocumental).buscar(any(float[].class), eq(3), eq(idsPermitidos));
        verifyNoMoreInteractions(almacenDocumental);
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @Test
    void propagaElErrorDelModeloSinConvertirloEnAbstencionNiReintentar() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        var error = new ExcepcionServicioExterno("Gemini", "Gemini respondió con estado HTTP 503", 503);
        when(modeloLenguaje.generarRespuesta(anyString())).thenThrow(error);

        ExcepcionServicioExterno resultado = assertThrows(
                ExcepcionServicioExterno.class, () -> servicio.consultar("pregunta", 3));

        assertSame(error, resultado);
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @Test
    void devuelvePasajesCuandoLaRespuestaUsaUnaCitaNoRecuperada()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Afirmación asociada a una cita inexistente [C9]."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertFalse(respuesta.respuesta().contains("cita inexistente"));
        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        assertEquals(2, respuesta.citas().size());
    }

    @Test
    void devuelvePasajesAnteUnaRespuestaEnBlanco() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("  "));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @Test
    void enviaIdsEstructuradosALaBusquedaVectorial() throws Exception {
        List<String> idsPermitidos = List.of("aviso");
        prepararRecuperacion(idsPermitidos, fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "El módulo debe estar habilitado [C1]."));

        servicio.consultar(
                "¿Cuál es la condición requerida?",
                3,
                AlcanceDocumental.soloDocumentos(idsPermitidos));

        verify(almacenDocumental).buscar(
                any(float[].class),
                eq(3),
                eq(idsPermitidos));
    }

    @Test
    void omiteFragmentosVaciosLimitaPorKYCompletaCamposOpcionales()
            throws Exception {
        String documentoExtenso = (
                "El servidor requiere una configuración específica para resultar afectado. "
        ).repeat(30);
        List<FragmentoRecuperado> resultados = List.of(
                fragmento(
                        "vacio", "doc-vacio", "", 1, 1,
                        10, 30, 0.5, "   "),
                fragmento(
                        "documento-aviso", "aviso-perfil", "", 2, 3,
                        null, null, 0.9, documentoExtenso),
                fragmento(
                        "extra", "aviso-extra", "aviso-extra.pdf", 3, 1,
                        10, 30, 0.8,
                        "Servidor ajusta su estrategia durante el combate."));
        prepararRecuperacion(List.of(), resultados, 1);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Servidor controla la distancia corta [C1]."));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cómo controla Servidor la distancia?",
                1);

        assertEquals(1, respuesta.citas().size());
        assertEquals("aviso-perfil", respuesta.citas().get(0).nombreFuente());
        assertNull(respuesta.citas().get(0).caracterInicio());
        assertNull(respuesta.citas().get(0).caracterFin());
    }

    @Test
    void noInvocaElModeloCuandoNoHayFragmentosUtiles() throws Exception {
        prepararRecuperacion(List.of(), List.of(), 3);

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals(
                "No hay información suficiente en los documentos proporcionados.",
                respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        verify(modeloLenguaje, never()).generarRespuesta(anyString());
    }

    @Test
    void limitaLaLongitudDeLosPasajesDeRespaldo() throws Exception {
        String pasajeLargo = (
                "Servidor mantiene el control de la distancia y castiga errores mínimos. "
        ).repeat(20).trim();
        prepararRecuperacion(
                List.of(),
                List.of(fragmento(
                        "documento-largo", "aviso", "aviso.pdf", 1, 1,
                        0, pasajeLargo.length(), 0.9, pasajeLargo)),
                1);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(""));
        RespuestaConsulta respuesta = servicio.consultar(
                "¿Qué información contiene el aviso del servidor?",
                1);

        assertTrue(respuesta.respuesta().contains(
                pasajeLargo.substring(0, 500) + "…» [C1]"));
        assertFalse(respuesta.respuesta().contains(
                pasajeLargo.substring(0, 501)));
    }

    @Test
    void admiteUnPasajeRecuperadoSinTexto() throws Exception {
        prepararRecuperacion(
                List.of(),
                List.of(fragmento(
                        "sin-texto", "doc", "doc.pdf", 1, 1,
                        null, null, 0.5, null)),
                1);

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 1);

        assertEquals(
                "No hay información suficiente en los documentos proporcionados.",
                respuesta.respuesta());
    }

    @Test
    void recorreLaGeneracionYLaValidacionDeUnaRespuestaMultiparte()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 2);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("""
                        El aviso exige una versión afectada del servidor [C1].
                        La mitigación consiste en actualizar o deshabilitar el módulo [C2].
                        """));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Qué condición exige el aviso y qué mitigación recomienda?",
                2);

        assertEquals(
                """
                - El aviso exige una versión afectada del servidor. [C1]
                - La mitigación consiste en actualizar o deshabilitar el módulo. [C2]""",
                respuesta.respuesta());
        assertEquals(
                List.of("C1", "C2"),
                respuesta.citas().stream().map(cita -> cita.id()).toList());
        verify(modeloLenguaje, times(1)).generarRespuesta(anyString());
    }

    @Test
    void unaCitaLexicaSerializaSuPuntajeYProcedenciaJuntoConElModo() throws Exception {
        var recuperacion = new ServicioRecuperacionDocumental(generadorVectores, almacenDocumental,
                ModoRecuperacion.LEXICA, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60);
        var servicioLexico = new ServicioConsultaDocumental(
                recuperacion, modeloLenguaje, new ValidadorRespuestaDocumental());
        var pasaje = fragmentosRecuperados().get(0).conPuntuacion(3.8);
        when(almacenDocumental.buscarLexico("condicion", 1, List.of())).thenReturn(List.of(pasaje));
        when(modeloLenguaje.generarRespuesta(anyString())).thenReturn(new RespuestaGenerada("Pasaje [C1]."));

        JsonNode respuesta = new ObjectMapper().valueToTree(servicioLexico.consultar("condicion", 1));

        assertEquals("LEXICA", respuesta.at("/recuperacion/modo").asText());
        assertTrue(respuesta.at("/recuperacion/degradada").isBoolean());
        assertFalse(respuesta.at("/recuperacion/degradada").asBoolean());
        assertEquals("C1", respuesta.at("/citas/0/id").asText());
        assertEquals("BM25", respuesta.at("/citas/0/tipo_puntuacion").asText());
        assertEquals(3.8, respuesta.at("/citas/0/puntuacion").asDouble());
        assertEquals(pasaje.idPunto(), respuesta.at("/citas/0/id_punto").asText());
    }

    private void prepararRecuperacion(
            List<String> idsDocumentosPermitidos,
            List<FragmentoRecuperado> resultado,
            int k) throws Exception {
        when(generadorVectores.generarVector(anyString()))
                .thenReturn(new float[]{1, 2, 3, 4, 5});
        when(almacenDocumental.buscar(
                any(float[].class),
                eq(k),
                eq(idsDocumentosPermitidos)))
                .thenReturn(resultado);
    }

    private List<FragmentoRecuperado> fragmentosRecuperados() {
        return List.of(
                fragmento(
                        "aviso-condicion", "aviso", "aviso.pdf", 2, 1,
                        120, 220, 0.91, CONDICION_REQUERIDA),
                fragmento(
                        "aviso-aplicacion", "aviso", "aviso.pdf", 2, 2,
                        221, 380, 0.82, MITIGACION_RECOMENDADA));
    }

    private FragmentoRecuperado fragmento(
            String id,
            String idDocumento,
            String nombreFuente,
            int pagina,
            int indiceFragmento,
            Integer caracterInicio,
            Integer caracterFin,
            double puntuacion,
            String texto) {
        return new FragmentoRecuperado(
                id,
                idDocumento,
                nombreFuente,
                pagina,
                indiceFragmento,
                caracterInicio,
                caracterFin,
                puntuacion,
                texto);
    }
}
