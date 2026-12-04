package com.rag.aplicacion;

import com.rag.aplicacion.modelo.*;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.CatalogoCve;
import com.rag.dto.RespuestaConsulta;
import com.rag.infraestructura.CatalogoCveSql;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PruebaAlcanceCveSemantico {
    @Test
    void sinIdentificadorConservaLaBusquedaGeneralSinConsultarElCatalogo() throws Exception {
        var catalogo = mock(com.rag.aplicacion.puerto.CatalogoCve.class);
        var almacen = mock(AlmacenDocumental.class);
        var servicio = new ServicioAlcanceDocumental(new InterpreteConsultasCve(), catalogo, almacen);
        assertEquals(AlcanceDocumental.SIN_RESTRICCION, servicio.resolver("Describí las vulnerabilidades"));
        verifyNoInteractions(catalogo, almacen);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void identificadoresExactosRestringenTodosLosModosSinConsultarFechas(ModoRecuperacion modo) throws Exception {
        comprobar("Describí cve-2021-44224 y CVE-2021-44224", List.of("apache"), modo);
        comprobar("Compará CVE-2021-44224 con CVE-2024-3094", List.of("apache", "xz"), modo);
        comprobar("Describí CVE-2021-44224 y CVE-2099-9999", List.of("apache"), modo);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void identificadorSinFichaNoAbreLaBusquedaATodoElCorpus(ModoRecuperacion modo) throws Exception {
        comprobar("Describí CVE-2099-9999", List.of(), modo);
    }

    private void comprobar(String pregunta, List<String> esperados, ModoRecuperacion modo) throws Exception {
        var catalogo = new CatalogoCveSql("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "ciber");
        catalogo.guardar(new FichaCve("apache", "https://example.invalid/apache",
                new DatosCve("CVE-2021-44224", null, null)));
        catalogo.guardar(new FichaCve("xz", "https://example.invalid/xz",
                new DatosCve("CVE-2024-3094", null, null)));
        var documental = mock(ServicioConsultaDocumental.class);
        when(documental.consultar(eq(pregunta), eq(6), any(AlcanceDocumental.class), eq(modo)))
                .thenReturn(new RespuestaConsulta("respuesta", List.of()));
        var interprete = new InterpreteConsultasCve();
        var orquestador = new OrquestadorConsultas(new ServicioClasificacionConsultas(interprete), documental,
                new ServicioConsultasEstructuradas(interprete, catalogo),
                new ServicioAlcanceDocumental(interprete, catalogo, mock(AlmacenDocumental.class)));
        orquestador.procesarConsulta(pregunta, 6, TipoConsulta.SEMANTICA, modo);
        var alcance = esperados.isEmpty() ? AlcanceDocumental.SIN_COINCIDENCIAS
                : AlcanceDocumental.soloDocumentos(esperados);
        verify(documental).consultar(pregunta, 6, alcance, modo);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void incluyeElPdfAunqueNoHayaFichaNvd(ModoRecuperacion modo) throws Exception {
        String pregunta = "¿Qué configuración requiere CVE-2024-3400?";
        var catalogo = mock(CatalogoCve.class);
        var almacen = mock(AlmacenDocumental.class);
        when(almacen.buscarDocumentosPdfPorCve(List.of("CVE-2024-3400")))
                .thenReturn(List.of("aviso-pdf", "aviso-pdf"));
        var interprete = new InterpreteConsultasCve();
        var documental = mock(ServicioConsultaDocumental.class);
        var alcance = AlcanceDocumental.soloDocumentos(List.of("aviso-pdf"));
        when(documental.consultar(pregunta, 18, alcance, modo))
                .thenReturn(new RespuestaConsulta("Configuración documentada.", List.of()));
        var orquestador = new OrquestadorConsultas(new ServicioClasificacionConsultas(interprete), documental,
                new ServicioConsultasEstructuradas(interprete, catalogo),
                new ServicioAlcanceDocumental(interprete, catalogo, almacen));

        orquestador.procesarConsulta(pregunta, 18, TipoConsulta.SEMANTICA, modo);

        verify(documental).consultar(pregunta, 18, alcance, modo);
    }

    @Test
    void uneFichaYPdfSinDuplicadosYConservaLosIdentificadoresExactos() throws Exception {
        var catalogo = mock(CatalogoCve.class);
        var almacen = mock(AlmacenDocumental.class);
        when(catalogo.buscar(any())).thenReturn(List.of(new FichaCve("ficha", "https://example.invalid",
                new DatosCve("CVE-2024-3400", null, null))));
        when(almacen.buscarDocumentosPdfPorCve(List.of("CVE-2024-3400", "CVE-2023-4966")))
                .thenReturn(List.of("pdf", "ficha"));
        var servicio = new ServicioAlcanceDocumental(new InterpreteConsultasCve(), catalogo, almacen);

        assertEquals(AlcanceDocumental.soloDocumentos(List.of("ficha", "pdf")),
                servicio.resolver("Compará cve-2024-3400, CVE-2024-3400 y CVE-2023-4966"));
    }

    @Test
    void unFalloAlBuscarPdfNoSePresentaComoAusenciaDeInformacion() throws Exception {
        var catalogo = mock(CatalogoCve.class);
        var almacen = mock(AlmacenDocumental.class);
        var fallo = new com.rag.error.ExcepcionServicioExterno("Qdrant", "no disponible");
        when(almacen.buscarDocumentosPdfPorCve(anyList())).thenThrow(fallo);
        var servicio = new ServicioAlcanceDocumental(new InterpreteConsultasCve(), catalogo, almacen);

        org.junit.jupiter.api.Assertions.assertSame(fallo, org.junit.jupiter.api.Assertions.assertThrows(
                com.rag.error.ExcepcionServicioExterno.class, () -> servicio.resolver("Describí CVE-2024-3400")));
    }
}
