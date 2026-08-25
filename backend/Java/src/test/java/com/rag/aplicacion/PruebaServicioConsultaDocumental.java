package com.rag.aplicacion;

import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.RespuestaConsulta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    private ServicioConsultaDocumental servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioConsultaDocumental(
                generadorVectores,
                almacenDocumental,
                modeloLenguaje);
    }

    @Test
    void devuelveSoloCitasReferenciadasPorElModelo() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(new RespuestaGenerada(
                        "La segunda fuente respalda esto [C2]."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals(1, respuesta.citas().size());
        assertEquals("C2", respuesta.citas().get(0).id());
        assertEquals("doc-b.pdf", respuesta.citas().get(0).nombreFuente());
    }

    @Test
    void recuperaFuentesCuandoElModeloOmiteReferencias() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(new RespuestaGenerada(
                        "Respuesta factual sin referencias."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals(2, respuesta.citas().size());
        assertTrue(respuesta.respuesta().contains("Fuentes recuperadas"));
        assertTrue(respuesta.respuesta().contains("[C1] [C2]"));
    }

    @Test
    void normalizaRespuestaInsuficienteYEliminaCitas() throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(new RespuestaGenerada(
                        "Los documentos no contienen información suficiente."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals(
                "No hay información suficiente en los documentos proporcionados.",
                respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
    }

    @Test
    void enviaIdsEstructuradosALaBusquedaVectorial() throws Exception {
        List<String> idsPermitidos = List.of("doc-a");
        prepararRecuperacion(idsPermitidos, fragmentosRecuperados());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(new RespuestaGenerada("Respuesta [C1]."));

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
        when(generadorVectores.generarVector(any(String.class)))
                .thenReturn(new float[] { 1, 2, 3, 4, 5 });
        when(almacenDocumental.buscar(
                any(float[].class), eq(1), eq(List.of())))
                .thenReturn(resultados);
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(new RespuestaGenerada("Respuesta extensa [C1]."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 1);

        assertEquals(1, respuesta.citas().size());
        assertEquals("doc-largo", respuesta.citas().get(0).nombreFuente());
        assertEquals(null, respuesta.citas().get(0).caracterInicio());
        assertEquals(null, respuesta.citas().get(0).caracterFin());
    }

    @Test
    void manejaRespuestaEnBlancoYBusquedaSinCandidatos() throws Exception {
        when(generadorVectores.generarVector(any(String.class)))
                .thenReturn(new float[] { 1, 2, 3, 4, 5 });
        when(almacenDocumental.buscar(
                any(float[].class), eq(3), eq(List.of())))
                .thenReturn(List.of());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(
                        new RespuestaGenerada("   "),
                        new RespuestaGenerada("Respuesta sin candidatos."));

        assertTrue(servicio.consultar("pregunta", 3).citas().isEmpty());
        assertTrue(servicio.consultar("pregunta", 3).citas().isEmpty());
    }

    @Test
    void ignoraReferenciasDesconocidasYRecuperaLasFuentes()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(new RespuestaGenerada("Afirmación [C9]."));

        RespuestaConsulta respuesta = servicio.consultar("pregunta", 3);

        assertEquals(2, respuesta.citas().size());
        assertTrue(respuesta.respuesta().contains("Fuentes recuperadas"));
    }

    @Test
    void reconoceLasVariantesDeRespuestaSinInformacionDocumental()
            throws Exception {
        prepararRecuperacion(List.of(), fragmentosRecuperados());
        when(modeloLenguaje.generarRespuesta(any(String.class)))
                .thenReturn(
                        new RespuestaGenerada(
                                "No hay información en los documentos."),
                        new RespuestaGenerada(
                                "No hay mención en el documento."),
                        new RespuestaGenerada(
                                "No se menciona en documentos."),
                        new RespuestaGenerada(
                                "No hay información suficiente."));

        assertTrue(servicio.consultar("pregunta", 3).citas().isEmpty());
        assertTrue(servicio.consultar("pregunta", 3).citas().isEmpty());
        assertTrue(servicio.consultar("pregunta", 3).citas().isEmpty());
        RespuestaConsulta sinMencionDocumental =
                servicio.consultar("pregunta", 3);
        assertEquals(2, sinMencionDocumental.citas().size());
    }

    private void prepararRecuperacion(
            List<String> idsDocumentosPermitidos,
            List<FragmentoRecuperado> resultado) throws Exception {
        when(generadorVectores.generarVector(any(String.class)))
                .thenReturn(new float[]{1, 2, 3, 4, 5});
        when(almacenDocumental.buscar(
                any(float[].class),
                eq(3),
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
