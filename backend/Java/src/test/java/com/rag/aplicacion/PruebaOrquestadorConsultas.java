package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.TipoConsulta;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ResultadoConsultaEstructurada;
import com.rag.dto.RecuperacionConsulta;
import com.rag.dto.RespuestaConsulta;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyString;

@ExtendWith(MockitoExtension.class)
class PruebaOrquestadorConsultas {

    @Mock
    private ServicioConsultaDocumental servicioDocumental;
    @Mock
    private ServicioConsultasEstructuradas servicioEstructurado;
    @Mock
    private ServicioAlcanceDocumental servicioAlcance;

    private OrquestadorConsultas orquestador() throws Exception {
        lenient().when(servicioAlcance.resolver(anyString())).thenReturn(AlcanceDocumental.SIN_RESTRICCION);
        return new OrquestadorConsultas(new ServicioClasificacionConsultas(new InterpreteConsultasCve()),
                servicioDocumental, servicioEstructurado, servicioAlcance);
    }

    @Test
    void consultaDocumentalConservaLaRespuestaYElModoDeRecuperacion() throws Exception {
        var esperada = new RespuestaConsulta("respuesta documental", List.of(),
                new RecuperacionConsulta(ModoRecuperacion.HIBRIDA, false));
        when(servicioDocumental.consultar("¿Qué describe el aviso de seguridad?", 5)).thenReturn(esperada);

        var respuesta = orquestador().procesarConsulta("¿Qué describe el aviso de seguridad?", 5);
        assertEquals(esperada.respuesta(), respuesta.respuesta());
        assertEquals(esperada.recuperacion(), respuesta.recuperacion());
        assertEquals(TipoConsulta.SEMANTICA, respuesta.tipoConsulta());
        verify(servicioEstructurado, never()).consultar(anyString());
    }

    @Test
    void propagaElFalloDelServicioDocumental() throws Exception {
        var fallo = new ExcepcionServicioExterno("Qdrant", "Qdrant no disponible");
        when(servicioDocumental.consultar("consulta", 4)).thenThrow(fallo);

        assertSame(fallo, assertThrows(ExcepcionServicioExterno.class,
                () -> orquestador().procesarConsulta("consulta", 4)));
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void combinaSoloDocumentosSeleccionadosYConservaElModo(ModoRecuperacion modo) throws Exception {
        String pregunta = "Explicá las CVE publicadas después de 2021";
        when(servicioEstructurado.consultar(pregunta)).thenReturn(
                new ResultadoConsultaEstructurada("datos exactos", List.of("doc-seleccionado"), true));
        when(servicioDocumental.consultar(pregunta, 6,
                AlcanceDocumental.soloDocumentos(List.of("doc-seleccionado")), modo))
                .thenReturn(new RespuestaConsulta("explicación [C1]", List.of(), new RecuperacionConsulta(modo, false)));
        var resultado = orquestador().procesarConsulta(pregunta, 6, null, modo);
        assertEquals(TipoConsulta.ESTRUCTURADA_SEMANTICA, resultado.tipoConsulta());
        assertEquals(modo, resultado.recuperacion().modo());
        assertTrue(resultado.respuesta().contains("datos exactos"));
        assertTrue(resultado.respuesta().contains("explicación [C1]"));
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void elModoNoDisparaRecuperacionEnUnaConsultaEstructurada(ModoRecuperacion modo) throws Exception {
        when(servicioEstructurado.consultar("¿Cuántas CVE hay?"))
                .thenReturn(new ResultadoConsultaEstructurada("3", List.of("doc"), true));
        var resultado = orquestador().procesarConsulta("¿Cuántas CVE hay?", 6, null, modo);
        assertEquals(TipoConsulta.ESTRUCTURADA, resultado.tipoConsulta());
        assertEquals("3", resultado.respuesta());
        verifyNoInteractions(servicioDocumental);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void permiteElegirModoSinCambiarLaClasificacion(ModoRecuperacion modo) throws Exception {
        when(servicioDocumental.consultar("Explicá el aviso", 6, AlcanceDocumental.SIN_RESTRICCION, modo))
                .thenReturn(new RespuestaConsulta("documental", List.of(), new RecuperacionConsulta(modo, false)));
        var resultado = orquestador().procesarConsulta("Explicá el aviso", 6, null, modo);
        assertEquals(TipoConsulta.SEMANTICA, resultado.tipoConsulta());
        assertEquals(modo, resultado.recuperacion().modo());
    }

    @Test
    void sinCoincidenciasOConsultaNoInterpretadaNoBuscaSinFiltro() throws Exception {
        for (boolean interpretada : List.of(true, false)) {
            when(servicioEstructurado.consultar("Explicá las CVE publicadas después de 2021"))
                    .thenReturn(new ResultadoConsultaEstructurada("sin resultados", List.of(), interpretada));
            assertEquals("sin resultados", orquestador().procesarConsulta(
                    "Explicá las CVE publicadas después de 2021", 6).respuesta());
        }
        verifyNoInteractions(servicioDocumental);
    }

    @Test
    void tipoExplicitoPrevaleceSobreElAutomatico() throws Exception {
        when(servicioEstructurado.consultar("consulta"))
                .thenReturn(new ResultadoConsultaEstructurada("no interpretada", List.of(), false));
        assertEquals(TipoConsulta.ESTRUCTURADA, orquestador().procesarConsulta(
                "consulta", 6, TipoConsulta.ESTRUCTURADA, null).tipoConsulta());
        verifyNoInteractions(servicioDocumental);
    }
}
