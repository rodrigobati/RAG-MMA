package com.rag.aplicacion;

import com.rag.aplicacion.modelo.*;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.configuracion.ConfiguracionAdaptadores;
import com.rag.configuracion.PropiedadesRag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PruebaPrioridadDescripcionesCve {
    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void descripcionFueraDelCorteEntraSinAlterarPuntuacionProcedenciaNiPregunta(ModoRecuperacion modo)
            throws Exception {
        for (String pregunta : List.of("¿Qué vulnerabilidad describe CVE-2021-44224 y a qué software afecta?",
                "Explicá en qué consiste la vulnerabilidad de las CVE publicadas antes de 2022.")) {
            var almacen = mock(AlmacenDocumental.class);
            var vectores = mock(GeneradorVectores.class);
            var candidatos = candidatos();
            var lexicos = new ArrayList<>(candidatos);
            var descripcion = lexicos.remove(12);
            lexicos.add(23, descripcion);
            if (modo != ModoRecuperacion.LEXICA) {
                when(vectores.generarVector(pregunta)).thenReturn(new float[]{1, 0});
                when(almacen.buscar(any(), anyInt(), eq(List.of("apache"))))
                        .thenAnswer(i -> candidatos.subList(0, i.getArgument(1)));
            }
            if (modo != ModoRecuperacion.VECTORIAL) {
                String consultaLexica = pregunta.replace("CVE-2021-44224", "").replaceAll("\\s+", " ");
                when(almacen.buscarLexico(consultaLexica, modo == ModoRecuperacion.HIBRIDA ? 30 : 6, List.of("apache")))
                        .thenAnswer(i -> lexicos.subList(0, i.getArgument(1)));
                lenient().when(almacen.buscarLexico(consultaLexica, 30, List.of("apache")))
                        .thenReturn(lexicos);
            }
            var resultado = servicio(almacen, vectores).recuperar(pregunta, 6,
                    AlcanceDocumental.soloDocumentos(List.of("apache")), modo);
            assertEquals(6, resultado.seleccionados().size());
            assertEquals("descripcion", resultado.seleccionados().get(0).idPunto());
            assertEquals(List.of("referencia-0", "referencia-1", "referencia-2", "referencia-3", "referencia-4"),
                    resultado.seleccionados().subList(1, 6).stream().map(FragmentoRecuperado::idPunto).toList());
            assertEquals(descripcion.conPuntuacion(0), resultado.seleccionados().get(0).conPuntuacion(0));
            double puntuacion = modo == ModoRecuperacion.HIBRIDA ? 1.0 / 73 + 1.0 / 84 : descripcion.puntuacion();
            assertEquals(puntuacion, resultado.seleccionados().get(0).puntuacion(), 1e-12);
            if (modo != ModoRecuperacion.LEXICA) {
                verify(vectores).generarVector(pregunta);
                verify(almacen).buscar(any(), eq(30), eq(List.of("apache")));
            } else {
                verifyNoInteractions(vectores);
            }
            if (modo != ModoRecuperacion.VECTORIAL) {
                verify(almacen).buscarLexico(pregunta.replace("CVE-2021-44224", "").replaceAll("\\s+", " "),
                        30, List.of("apache"));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"¿Cuál es la IP del servidor de CVE-2021-44224?",
            "Describí las métricas CVSS de CVE-2021-44224", "¿Qué fecha de publicación tiene CVE-2021-44224?",
            "Explicá la mitigación de CVE-2021-44224"})
    void otrasIntencionesConservanElCorteYElOrden(String pregunta) throws Exception {
        var almacen = mock(AlmacenDocumental.class);
        var vectores = mock(GeneradorVectores.class);
        when(vectores.generarVector(pregunta)).thenReturn(new float[]{1, 0});
        var primeros = candidatos().subList(0, 6);
        when(almacen.buscar(any(), eq(6), eq(List.of("apache")))).thenReturn(primeros);
        var resultado = servicio(almacen, vectores).recuperar(pregunta, 6,
                AlcanceDocumental.soloDocumentos(List.of("apache")), ModoRecuperacion.VECTORIAL);
        assertEquals(primeros, resultado.seleccionados());
        verify(almacen).buscar(any(), eq(6), eq(List.of("apache")));
    }

    private ServicioRecuperacionDocumental servicio(AlmacenDocumental almacen, GeneradorVectores vectores) {
        var propiedades = new PropiedadesRag(
                new PropiedadesRag.Qdrant("http://example.invalid", "prueba", 384, "Cosine", 0.2),
                new PropiedadesRag.Recuperacion(ModoRecuperacion.VECTORIAL, 30, 30, 60, 1.2, 0.75, 10),
                null, null, PropiedadesRag.ProveedorLlm.OLLAMA, "", "", null, null, null);
        return new ConfiguracionAdaptadores().servicioRecuperacionDocumental(propiedades, almacen, vectores);
    }

    @Test
    void sinRestriccionNoAmpliaCandidatosYSinCoincidenciasNoBusca() throws Exception {
        String pregunta = "Describí la vulnerabilidad";
        var almacen = mock(AlmacenDocumental.class);
        var vectores = mock(GeneradorVectores.class);
        var servicio = servicio(almacen, vectores);
        var vacio = servicio.recuperar(pregunta, 6, AlcanceDocumental.SIN_COINCIDENCIAS);
        assertTrue(vacio.seleccionados().isEmpty());
        verifyNoInteractions(almacen, vectores);
        when(vectores.generarVector(pregunta)).thenReturn(new float[]{1, 0});
        when(almacen.buscar(any(), eq(6), eq(List.of()))).thenReturn(candidatos().subList(0, 6));
        var resultado = servicio.recuperar(pregunta, 6, AlcanceDocumental.SIN_RESTRICCION);
        assertEquals(candidatos().subList(0, 6), resultado.seleccionados());
        verify(almacen).buscar(any(), eq(6), eq(List.of()));
    }

    private List<FragmentoRecuperado> candidatos() {
        var lista = new ArrayList<FragmentoRecuperado>();
        for (int i = 0; i < 30; i++) {
            String texto = i == 12 ? "\"descriptions\": [{\"lang\":\"es\",\"value\":\"Descripción del fallo del proxy.\"}]"
                    : "\"references\": [{\"url\":\"https://example.invalid/aviso\"}]";
            lista.add(new FragmentoRecuperado(i == 12 ? "descripcion" : "referencia-" + i, "apache",
                    "https://nvd.nist.gov/vuln/detail/CVE-2021-44224", null, i + 1, i * 550, i * 550 + 600,
                    0.9 - i / 100.0, texto));
        }
        return lista;
    }
}
