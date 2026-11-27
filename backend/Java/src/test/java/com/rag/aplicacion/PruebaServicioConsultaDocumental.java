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
    private static final String FORTALEZA_TOPURIA =
            "La principal fortaleza táctica de Ilia Topuria es la capacidad "
                    + "de castigar errores mínimos.";
    private static final String USO_DE_LA_FORTALEZA =
            "Topuria aprovecha una mala lectura de distancia, un cambio de postura "
                    + "o un paso mal ubicado para conectar golpes de alto impacto.";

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
                        "Topuria aprovecha errores de distancia para conectar "
                                + "golpes de alto impacto [C2]."));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cómo aprovecha Topuria los errores de distancia?",
                3);

        assertEquals(
                "- Topuria aprovecha errores de distancia para conectar "
                        + "golpes de alto impacto. [C2]",
                respuesta.respuesta());
        assertEquals(1, respuesta.citas().size());
        assertEquals("C2", respuesta.citas().get(0).id());

        ArgumentCaptor<String> instruccion = ArgumentCaptor.forClass(String.class);
        verify(modeloLenguaje, times(1))
                .generarRespuesta(instruccion.capture());
        assertTrue(instruccion.getValue().contains(
                "Pregunta: ¿Cómo aprovecha Topuria los errores de distancia?"));
        assertTrue(instruccion.getValue().contains(FORTALEZA_TOPURIA));
        assertTrue(instruccion.getValue().contains(USO_DE_LA_FORTALEZA));
        assertTrue(instruccion.getValue().contains("[C1] Documento: topuria.pdf"));
        assertTrue(instruccion.getValue().contains("[C2] Documento: topuria.pdf"));
        assertTrue(instruccion.getValue().contains("\"" + RESPUESTA_INSUFICIENTE + "\""));
        assertFalse(instruccion.getValue().contains("\"afirmaciones\""));
    }

    @Test
    void conservaLaAbstencionDelModeloAunqueExistanFragmentos()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "No hay información suficiente en los documentos proporcionados."));
        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cuáles son sus fortalezas?",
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
                        + "\nTopuria aprovecha errores de distancia [C2]."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals("- Topuria aprovecha errores de distancia. [C2]", respuesta.respuesta());
        assertEquals(List.of("C2"), respuesta.citas().stream().map(cita -> cita.id()).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Topuria castiga errores mínimos.",
            "Topuria castiga errores mínimos [C9]."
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
                .thenReturn(new RespuestaGenerada("Topuria castiga errores mínimos."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        assertEquals(2, respuesta.citas().size());
        verify(modeloLenguaje).generarRespuesta(anyString());
    }

    @Test
    void conservaLaAbstencionSinAmpliarElAlcanceDocumental() throws Exception {
        List<String> idsPermitidos = List.of("topuria");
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
        List<String> idsPermitidos = List.of("topuria");
        prepararRecuperacion(idsPermitidos, fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Topuria castiga errores mínimos [C1]."));

        servicio.consultar(
                "¿Cuál es la principal fortaleza de Topuria?",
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
        String perfilExtenso = (
                "Topuria controla la distancia corta y mantiene una postura equilibrada. "
        ).repeat(30);
        List<FragmentoRecuperado> resultados = List.of(
                fragmento(
                        "vacio", "doc-vacio", "", 1, 1,
                        10, 30, 0.5, "   "),
                fragmento(
                        "perfil-topuria", "topuria-perfil", "", 2, 3,
                        null, null, 0.9, perfilExtenso),
                fragmento(
                        "extra", "topuria-extra", "topuria-extra.pdf", 3, 1,
                        10, 30, 0.8,
                        "Topuria ajusta su estrategia durante el combate."));
        prepararRecuperacion(List.of(), resultados, 1);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Topuria controla la distancia corta [C1]."));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cómo controla Topuria la distancia?",
                1);

        assertEquals(1, respuesta.citas().size());
        assertEquals("topuria-perfil", respuesta.citas().get(0).nombreFuente());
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
                "Topuria mantiene el control de la distancia y castiga errores mínimos. "
        ).repeat(20).trim();
        prepararRecuperacion(
                List.of(),
                List.of(fragmento(
                        "perfil-largo", "topuria", "topuria.pdf", 1, 1,
                        0, pasajeLargo.length(), 0.9, pasajeLargo)),
                1);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(""));
        RespuestaConsulta respuesta = servicio.consultar(
                "¿Qué información contiene el perfil de Topuria?",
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
                        La principal fortaleza táctica de Topuria es castigar errores mínimos [C1].
                        La utiliza aprovechando errores de distancia, postura o posición [C2].
                        """));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cuál es la principal fortaleza de Topuria y cómo la utiliza?",
                2);

        assertEquals(
                """
                - La principal fortaleza táctica de Topuria es castigar errores mínimos. [C1]
                - La utiliza aprovechando errores de distancia, postura o posición. [C2]""",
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
        when(almacenDocumental.buscarLexico("fortaleza", 1, List.of())).thenReturn(List.of(pasaje));
        when(modeloLenguaje.generarRespuesta(anyString())).thenReturn(new RespuestaGenerada("Pasaje [C1]."));

        JsonNode respuesta = new ObjectMapper().valueToTree(servicioLexico.consultar("fortaleza", 1));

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
                        "topuria-fortaleza", "topuria", "topuria.pdf", 2, 1,
                        120, 220, 0.91, FORTALEZA_TOPURIA),
                fragmento(
                        "topuria-aplicacion", "topuria", "topuria.pdf", 2, 2,
                        221, 380, 0.82, USO_DE_LA_FORTALEZA));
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
