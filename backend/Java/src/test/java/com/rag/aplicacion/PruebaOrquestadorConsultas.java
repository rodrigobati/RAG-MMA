package com.rag.aplicacion;

import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.dto.RecuperacionConsulta;
import com.rag.dto.RespuestaConsulta;
import com.rag.dto.Cita;
import com.rag.aplicacion.modelo.ClasificacionConsulta;
import com.rag.aplicacion.modelo.TipoConsulta;
import com.rag.aplicacion.modelo.ResultadoConsultaEstructurada;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaOrquestadorConsultas {

    @Mock
    private ServicioClasificacionConsultas clasificador;
    @Mock
    private ServicioConsultaDocumental servicioSemantico;
    @Mock
    private ServicioConsultasEstructuradas servicioEstructurado;

    private OrquestadorConsultas servicio;

    @BeforeEach
    void preparar() {
        servicio = new OrquestadorConsultas(clasificador, servicioSemantico, servicioEstructurado);
    }

    @Test
    void consultaSemanticaDevuelveRespuestaRag() throws Exception {
        RespuestaConsulta esperada = new RespuestaConsulta("respuesta semantica", List.of());
        when(clasificador.clasificar("fortalezas de Topuria")).thenReturn(clasificacion(TipoConsulta.SEMANTICA));
        when(servicioSemantico.consultar("fortalezas de Topuria", 5)).thenReturn(esperada);

        RespuestaConsulta actual = servicio.procesarConsulta("fortalezas de Topuria", 5);

        assertSame(esperada, actual);
        verify(servicioEstructurado, never()).ejecutarConsultaEstructuradaConCoincidencias(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void propagaFalloDeDependenciaSemantica() throws Exception {
        ExcepcionServicioExterno fallo = new ExcepcionServicioExterno("Qdrant", "Qdrant no disponible");
        when(clasificador.clasificar("consulta")).thenReturn(clasificacion(TipoConsulta.SEMANTICA));
        when(servicioSemantico.consultar("consulta", 4)).thenThrow(fallo);

        ExcepcionServicioExterno excepcionLanzada = assertThrows(
                ExcepcionServicioExterno.class,
                () -> servicio.procesarConsulta("consulta", 4));

        assertSame(fallo, excepcionLanzada);
    }

    @Test
    void consultaEstructuradaSemanticaFiltraBusquedaPorIds() throws Exception {
        List<String> idDocumentos = List.of("ilia", "merab");
        AlcanceDocumental alcance = AlcanceDocumental.soloDocumentos(idDocumentos);
        Cita cita = cita("C1", "ilia");
        var recuperacion = new RecuperacionConsulta(ModoRecuperacion.HIBRIDA, false);
        when(clasificador.clasificar("compara georgianos")).thenReturn(clasificacion(TipoConsulta.ESTRUCTURADA_SEMANTICA));
        when(servicioEstructurado.ejecutarConsultaEstructuradaConCoincidencias("compara georgianos"))
                .thenReturn(new ResultadoConsultaEstructurada("Datos de dos luchadores", idDocumentos, true));
        when(servicioSemantico.consultar("compara georgianos", 4, alcance))
                .thenReturn(new RespuestaConsulta("Analisis contextual [C1]", List.of(cita), recuperacion));

        RespuestaConsulta respuesta = servicio.procesarConsulta("compara georgianos", 4);

        assertTrue(respuesta.respuesta().contains("=== DATOS ESTRUCTURADOS ==="));
        assertTrue(respuesta.respuesta().contains("Datos de dos luchadores"));
        assertTrue(respuesta.respuesta().contains("Analisis contextual [C1]"));
        assertEquals(List.of(cita), respuesta.citas());
        assertEquals(recuperacion, respuesta.recuperacion());
        verify(servicioSemantico).consultar("compara georgianos", 4, alcance);
    }

    @Test
    void consultaEstructuradaSemanticaOmiteBusquedaVectorialSinCoincidencias() throws Exception {
        when(clasificador.clasificar("analiza campeones de Marte")).thenReturn(clasificacion(TipoConsulta.ESTRUCTURADA_SEMANTICA));
        when(servicioEstructurado.ejecutarConsultaEstructuradaConCoincidencias("analiza campeones de Marte"))
                .thenReturn(new ResultadoConsultaEstructurada("No se encontraron luchadores", List.of(), true));

        RespuestaConsulta respuesta = servicio.procesarConsulta("analiza campeones de Marte", 3);

        assertEquals("No se encontraron luchadores", respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        verify(servicioSemantico, never()).consultar(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any(AlcanceDocumental.class));
    }

    @Test
    void consultaNoInterpretadaUsaBusquedaSemanticaSinFiltro() throws Exception {
        RespuestaConsulta respuestaSemantica = new RespuestaConsulta("respuesta", List.of());
        when(clasificador.clasificar("consulta ambigua")).thenReturn(clasificacion(TipoConsulta.ESTRUCTURADA_SEMANTICA));
        when(servicioEstructurado.ejecutarConsultaEstructuradaConCoincidencias("consulta ambigua"))
                .thenReturn(new ResultadoConsultaEstructurada("sin interpretar", List.of(), false));
        when(servicioSemantico.consultar("consulta ambigua", 7)).thenReturn(respuestaSemantica);

        assertSame(respuestaSemantica, servicio.procesarConsulta("consulta ambigua", 7));
        verify(servicioSemantico).consultar("consulta ambigua", 7);
    }

    @Test
    void consultaEstructuradaNoInventaCitasDeFragmentos() throws Exception {
        when(clasificador.clasificar("cuantos luchadores hay")).thenReturn(clasificacion(TipoConsulta.ESTRUCTURADA));
        when(servicioEstructurado.ejecutarConsultaEstructurada("cuantos luchadores hay")).thenReturn("Hay 2 luchadores");

        RespuestaConsulta respuesta = servicio.procesarConsulta("cuantos luchadores hay", 5);

        assertEquals("Hay 2 luchadores", respuesta.respuesta());
        assertTrue(respuesta.citas().isEmpty());
        verify(servicioSemantico, never()).consultar(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    private ClasificacionConsulta clasificacion(TipoConsulta tipo) {
        return ClasificacionConsulta.builder()
                .tipo(tipo)
                .razonamiento("test")
                .confianza(1.0)
                .build();
    }

    private Cita cita(String id, String idDocumento) {
        return new Cita(id, idDocumento + ":p1:c1", "point", idDocumento, idDocumento + ".pdf",
                1, 1, 0, 20, 0.8, "texto");
    }
}
