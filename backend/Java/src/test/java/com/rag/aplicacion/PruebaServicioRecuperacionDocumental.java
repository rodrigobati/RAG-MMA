package com.rag.aplicacion;

import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioRecuperacionDocumental {
    private static final String PREGUNTA = "configuración del servidor";
    private static final float[] VECTOR = {1, 0};
    private static final AlcanceDocumental SIN_FILTRO = AlcanceDocumental.SIN_RESTRICCION;

    @Mock
    private GeneradorVectores vectores;

    @Mock
    private AlmacenDocumental almacen;

    @Test
    void conservaLaPreguntaDeOrientacionSinAgregarConsultas() throws Exception {
        String pregunta = "CVE-2099-12345 ¿Qué debería comprobar y qué recaudos tomar?";
        var alcance = AlcanceDocumental.soloDocumentos(List.of("aviso-servidor"));
        var pasaje = fragmento("A", 0.9, "El aviso indica comprobar la configuración del servidor.");
        when(vectores.generarVector(pregunta)).thenReturn(VECTOR);
        when(almacen.buscar(VECTOR, 2, alcance.ids())).thenReturn(List.of(pasaje));

        var resultado = servicio(ModoRecuperacion.VECTORIAL).recuperar(pregunta, 2, alcance);

        assertEquals(List.of(pasaje), resultado.seleccionados());
        org.mockito.Mockito.verify(vectores).generarVector(pregunta);
        org.mockito.Mockito.verify(almacen).buscar(VECTOR, 2, alcance.ids());
        org.mockito.Mockito.verifyNoMoreInteractions(vectores, almacen);
    }

    @Test
    void fusionaPorPosicionConElMismoFiltroYConservaLosPuntajesOriginales() throws Exception {
        var alcance = AlcanceDocumental.soloDocumentos(List.of("aviso-servidor"));
        var a = fragmento("A", 0.9, "evidencia A");
        var b = fragmento("B", 0.7, "evidencia B");
        var c = fragmento("C", 19, "evidencia C");
        var aLexico = a.conPuntuacion(9);
        when(vectores.generarVector(PREGUNTA)).thenReturn(VECTOR);
        when(almacen.buscar(VECTOR, 25, alcance.ids())).thenReturn(List.of(a, b));
        when(almacen.buscarLexico(PREGUNTA, 30, alcance.ids())).thenReturn(List.of(c, aLexico));

        var resultado = servicio(ModoRecuperacion.HIBRIDA).recuperar(PREGUNTA, 2, alcance);

        assertEquals(TipoPuntuacion.RRF, resultado.tipoPuntuacion());
        assertEquals(List.of("A", "C"), resultado.seleccionados().stream()
                .map(FragmentoRecuperado::idPunto).toList());
        assertEquals(1.0 / 61 + 1.0 / 62, resultado.seleccionados().get(0).puntuacion(), 1e-12);
        assertEquals(1.0 / 61, resultado.seleccionados().get(1).puntuacion(), 1e-12);
        assertEquals(1, resultado.duplicados());
        assertEquals(List.of(a, b), resultado.vectoriales());
        assertEquals(List.of(c, aLexico), resultado.lexicos());
    }

    @Test
    void desempataPorIdYUnaRamaVaciaPuedeComplementarElResultado() throws Exception {
        var a = fragmento("A", 0.5, "evidencia A");
        var b = fragmento("B", 9, "evidencia B");
        var consulta = servicio(ModoRecuperacion.HIBRIDA);
        when(vectores.generarVector(PREGUNTA)).thenReturn(VECTOR);
        when(almacen.buscar(VECTOR, 25, List.of())).thenReturn(List.of(a));
        when(almacen.buscarLexico(PREGUNTA, 30, List.of()))
                .thenReturn(List.of(b), List.of(), List.of());
        assertEquals("A", consulta.recuperar(PREGUNTA, 1, SIN_FILTRO).seleccionados().get(0).idPunto());
        assertEquals(List.of(a.conPuntuacion(1.0 / 61)),
                consulta.recuperar(PREGUNTA, 2, SIN_FILTRO).seleccionados());

        when(almacen.buscar(VECTOR, 25, List.of())).thenReturn(List.of());
        assertTrue(consulta.recuperar(PREGUNTA, 2, SIN_FILTRO).seleccionados().isEmpty());
    }

    @Test
    void bm25ConservaElPuntajeYNoLlamaAlGeneradorDeVectores() throws Exception {
        var resultadoEsperado = fragmento("A", 5.1, "evidencia");
        when(almacen.buscarLexico(PREGUNTA, 1, List.of())).thenReturn(List.of(resultadoEsperado));

        var resultado = servicio(ModoRecuperacion.LEXICA).recuperar(PREGUNTA, 1, SIN_FILTRO);

        assertEquals(TipoPuntuacion.BM25, resultado.tipoPuntuacion());
        assertEquals(List.of(resultadoEsperado), resultado.seleccionados());
        verifyNoInteractions(vectores);
    }

    @Test
    void unaRamaNoSumaDosVecesElMismoPuntoYOmitirUnVacioNoMueveLasPosiciones() throws Exception {
        var a = fragmento("A", 0.9, "evidencia");
        when(vectores.generarVector(PREGUNTA)).thenReturn(VECTOR);
        when(almacen.buscar(VECTOR, 25, List.of()))
                .thenReturn(List.of(fragmento("vacio", 1, " "), a, a));

        var resultado = servicio(ModoRecuperacion.HIBRIDA).recuperar(PREGUNTA, 3, SIN_FILTRO);

        assertEquals(List.of(a.conPuntuacion(1.0 / 62)), resultado.seleccionados());
        assertEquals(1, resultado.duplicados());
    }

    @Test
    void noAbreElAlcanceSiElFiltroNoTieneCoincidencias() throws Exception {
        var resultado = servicio(ModoRecuperacion.HIBRIDA)
                .recuperar(PREGUNTA, 6, AlcanceDocumental.SIN_COINCIDENCIAS);

        assertTrue(resultado.seleccionados().isEmpty());
        verifyNoInteractions(almacen, vectores);
        assertThrows(IllegalArgumentException.class, () -> AlcanceDocumental.soloDocumentos(List.of()));
        assertThrows(IllegalArgumentException.class, () -> AlcanceDocumental.soloDocumentos(List.of(" ")));
    }

    @Test
    void unaRamaFallidaImpideDevolverExitoHibrido() throws Exception {
        var fallo = new ExcepcionServicioExterno("Qdrant", "timeout", 504);
        when(almacen.buscarLexico(PREGUNTA, 30, List.of())).thenThrow(fallo);

        assertSame(fallo, assertThrows(ExcepcionServicioExterno.class,
                () -> servicio(ModoRecuperacion.HIBRIDA).recuperar(PREGUNTA, 6, SIN_FILTRO)));
        verifyNoInteractions(vectores);
    }

    @Test
    void rechazaCombinarDosVersionesDistintasDelMismoPunto() throws Exception {
        when(vectores.generarVector(PREGUNTA)).thenReturn(VECTOR);
        when(almacen.buscar(VECTOR, 25, List.of()))
                .thenReturn(List.of(fragmento("A", 0.8, "texto anterior")));
        when(almacen.buscarLexico(PREGUNTA, 30, List.of()))
                .thenReturn(List.of(fragmento("A", 2, "texto nuevo")));

        assertThrows(ExcepcionServicioExterno.class,
                () -> servicio(ModoRecuperacion.HIBRIDA).recuperar(PREGUNTA, 6, SIN_FILTRO));
    }

    private ServicioRecuperacionDocumental servicio(ModoRecuperacion modo) {
        return new ServicioRecuperacionDocumental(vectores, almacen, modo,
                TipoPuntuacion.SIMILITUD_COSENO, 25, 30, 60);
    }

    @Test
    void elIdentificadorYaFiltradoNoDominaBm25YLaPreguntaVectorialSeConserva() throws Exception {
        String pregunta = "Describí CVE-2021-44224 y cve-2024-3094";
        var alcance = AlcanceDocumental.soloDocumentos(List.of("apache", "xz"));
        when(almacen.buscarLexico("Describí y", 30, alcance.ids())).thenReturn(List.of());
        when(vectores.generarVector(pregunta)).thenReturn(VECTOR);
        when(almacen.buscar(VECTOR, 25, alcance.ids())).thenReturn(List.of());
        servicio(ModoRecuperacion.HIBRIDA).recuperar(pregunta, 6, alcance);
        org.mockito.Mockito.verify(almacen).buscarLexico("Describí y", 30, alcance.ids());
        org.mockito.Mockito.verify(vectores).generarVector(pregunta);
    }

    @Test
    void noRetiraElIdentificadorSinFiltroNiDeUnaPreguntaQueSoloContieneElId() throws Exception {
        for (var alcance : List.of(SIN_FILTRO, AlcanceDocumental.soloDocumentos(List.of("apache")))) {
            when(almacen.buscarLexico("CVE-2021-44224", 6, alcance.ids())).thenReturn(List.of());
            servicio(ModoRecuperacion.LEXICA).recuperar("CVE-2021-44224", 6, alcance);
        }
        String pregunta = "Describí CVE-2021-44224";
        when(almacen.buscarLexico(pregunta, 6, List.of())).thenReturn(List.of());
        servicio(ModoRecuperacion.LEXICA).recuperar(pregunta, 6, SIN_FILTRO);
        org.mockito.Mockito.verify(almacen).buscarLexico(pregunta, 6, List.of());
    }

    private FragmentoRecuperado fragmento(String id, double score, String texto) {
        return new FragmentoRecuperado(id, "aviso-servidor", "aviso-servidor.pdf", 1, 0, 0, 12, score, texto);
    }
}
