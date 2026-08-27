package com.rag.aplicacion;

import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.ResultadoValidacionDocumental;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.Cita;
import com.rag.dto.RespuestaConsulta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioConsultaDocumental {

    @Mock
    private GeneradorVectores generadorVectores;
    @Mock
    private AlmacenDocumental almacenDocumental;
    @Mock
    private ModeloLenguaje modeloLenguaje;
    @Mock
    private ValidadorRespuestaDocumental validadorRespuesta;

    private ServicioConsultaDocumental servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioConsultaDocumental(
                generadorVectores,
                almacenDocumental,
                modeloLenguaje,
                validadorRespuesta);
    }

    @Test
    void devuelveSoloLaRespuestaYLasCitasAprobadasPorElValidador()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Afirmación uno [C1].\nAfirmación dos [C2]."));
        when(validadorRespuesta.validar(anyString(), anyList()))
                .thenAnswer(invocacion -> {
                    List<Cita> citas = invocacion.getArgument(1);
                    return new ResultadoValidacionDocumental(
                            "- Afirmación dos [C2].",
                            List.of(citas.get(1)),
                            true);
                });

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals("- Afirmación dos [C2].", respuesta.respuesta());
        assertEquals(1, respuesta.citas().size());
        assertEquals("C2", respuesta.citas().get(0).id());
    }

    @Test
    @SuppressWarnings("unchecked")
    void reintentaCuandoLaPrimeraGeneracionIgnoraContextoRelevante()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(
                        new RespuestaGenerada(
                                "No hay información suficiente en los documentos."),
                        new RespuestaGenerada(
                                "La presión está descrita en el perfil [C1]."));
        when(validadorRespuesta.validar(anyString(), anyList()))
                .thenAnswer(invocacion -> new ResultadoValidacionDocumental(
                        "- La presión está descrita en el perfil [C1].",
                        List.of(((List<Cita>) invocacion.getArgument(1)).get(0)),
                        true));

        RespuestaConsulta respuesta = servicio.consultar(
                "¿Cuáles son sus fortalezas?",
                3);

        assertTrue(respuesta.respuesta().contains("presión"));
        assertEquals(List.of("C1"), respuesta.citas().stream().map(Cita::id).toList());

        ArgumentCaptor<String> instrucciones = ArgumentCaptor.forClass(String.class);
        verify(modeloLenguaje, times(2)).generarRespuesta(instrucciones.capture());
        assertTrue(instrucciones.getAllValues().get(1).contains("REVISIÓN GUIADA"));
    }

    @Test
    void devuelvePasajesCuandoElModeloInsisteEnQueNoHayInformacion()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Los documentos no contienen información suficiente."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta amplia", 3);

        assertTrue(respuesta.respuesta().startsWith(
                "No se pudo generar una síntesis completamente respaldada."));
        assertTrue(respuesta.respuesta().contains("«Texto de A» [C1]"));
        assertEquals(2, respuesta.citas().size());
        verify(modeloLenguaje, times(2)).generarRespuesta(anyString());
        verify(validadorRespuesta, never()).validar(anyString(), anyList());
    }

    @Test
    void devuelvePasajesCuandoLaRespuestaNoSuperaLaVerificacion()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "Afirmación asociada a una cita incorrecta [C1]."));
        when(validadorRespuesta.validar(anyString(), anyList()))
                .thenReturn(ResultadoValidacionDocumental.noVerificable());

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertFalse(respuesta.respuesta().contains("cita incorrecta"));
        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        assertEquals(2, respuesta.citas().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "No hay información en los documentos.",
            "No hay mención en el documento.",
            "No se menciona en documentos.",
            "Los documentos no contienen información relevante."
    })
    @SuppressWarnings("unchecked")
    void reconoceVariantesDeRechazoYSolicitaRevision(String rechazo)
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(
                        new RespuestaGenerada(rechazo),
                        new RespuestaGenerada("Dato respaldado [C1]."));
        when(validadorRespuesta.validar(anyString(), anyList()))
                .thenAnswer(invocacion -> new ResultadoValidacionDocumental(
                        "- Dato respaldado [C1].",
                        List.of(((List<Cita>) invocacion.getArgument(1)).get(0)),
                        true));

        assertEquals(
                "- Dato respaldado [C1].",
                servicio.consultar("pregunta", 3).respuesta());
        verify(modeloLenguaje, times(2)).generarRespuesta(anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void reintentaTambienUnaRespuestaEnBlanco() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(
                        new RespuestaGenerada("  "),
                        new RespuestaGenerada("Dato respaldado [C1]."));
        when(validadorRespuesta.validar(anyString(), anyList()))
                .thenAnswer(invocacion -> new ResultadoValidacionDocumental(
                        "- Dato respaldado [C1].",
                        List.of(((List<Cita>) invocacion.getArgument(1)).get(0)),
                        true));

        assertEquals(
                "- Dato respaldado [C1].",
                servicio.consultar("pregunta", 3).respuesta());
    }

    @Test
    void devuelvePasajesSiElSegundoIntentoTambienQuedaEnBlanco()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("  "));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertTrue(respuesta.respuesta().contains("pasajes recuperados"));
        verify(validadorRespuesta, never()).validar(anyString(), anyList());
    }

    @Test
    void enviaIdsEstructuradosALaBusquedaVectorial() throws Exception {
        List<String> idsPermitidos = List.of("doc-a");
        prepararRecuperacion(idsPermitidos, fragmentosRecuperados(), 3);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("Respuesta [C1]."));
        aprobarPrimeraCita();

        servicio.consultar("pregunta filtrada", 3, idsPermitidos);

        verify(almacenDocumental).buscar(
                any(float[].class),
                eq(3),
                eq(idsPermitidos));
    }

    @Test
    void omiteFragmentosVaciosLimitaPorKYCompletaCamposOpcionales()
            throws Exception {
        List<FragmentoRecuperado> resultados = List.of(
                fragmento(
                        "vacio", "doc-vacio", "", 1, 1,
                        10, 30, 0.5, "   "),
                fragmento(
                        "largo", "doc-largo", "", 2, 3,
                        null, null, 0.9, "x".repeat(1700)),
                fragmento(
                        "extra", "doc-extra", "extra.pdf", 3, 1,
                        10, 30, 0.8, "No debe usarse"));
        prepararRecuperacion(List.of(), resultados, 1);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("Respuesta extensa [C1]."));
        aprobarPrimeraCita();

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 1);

        assertEquals(1, respuesta.citas().size());
        assertEquals("doc-largo", respuesta.citas().get(0).nombreFuente());
        assertEquals(null, respuesta.citas().get(0).caracterInicio());
        assertEquals(null, respuesta.citas().get(0).caracterFin());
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
        verify(validadorRespuesta, never()).validar(anyString(), anyList());
    }

    @Test
    void limitaLaLongitudDeLosPasajesDeRespaldo() throws Exception {
        prepararRecuperacion(
                List.of(),
                List.of(fragmento(
                        "largo", "doc-largo", "largo.pdf", 1, 1,
                        0, 700, 0.9, "x".repeat(700))),
                1);
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(
                        "No hay información en los documentos."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 1);

        assertTrue(respuesta.respuesta().contains("x".repeat(500) + "…» [C1]"));
        assertFalse(respuesta.respuesta().contains("x".repeat(501)));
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

    @SuppressWarnings("unchecked")
    private void aprobarPrimeraCita() {
        when(validadorRespuesta.validar(anyString(), anyList()))
                .thenAnswer(invocacion -> {
                    List<Cita> citas = invocacion.getArgument(1);
                    return new ResultadoValidacionDocumental(
                            "- Respuesta extensa [C1].",
                            List.of(citas.get(0)),
                            true);
                });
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
                        "punto-a", "doc-a", "a.pdf", 1, 2,
                        10, 30, 0.91, "Texto de A"),
                fragmento(
                        "punto-b", "doc-b", "doc-b.pdf", 2, 1,
                        10, 30, 0.82, "Texto de B"));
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
