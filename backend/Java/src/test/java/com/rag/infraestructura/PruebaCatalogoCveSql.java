package com.rag.infraestructura;

import com.rag.aplicacion.InterpreteConsultasCve;
import com.rag.aplicacion.ServicioConsultasEstructuradas;
import com.rag.aplicacion.modelo.ConsultaCve;
import com.rag.aplicacion.modelo.DatosCve;
import com.rag.aplicacion.modelo.FichaCve;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PruebaCatalogoCveSql {
    @TempDir
    Path temporal;
    private InterpreteConsultasCve interprete = new InterpreteConsultasCve();

    private CatalogoCveSql nuevo() {
        return new CatalogoCveSql("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "ciber");
    }

    private FichaCve ficha(String doc, String cve, String publicada, String modificada) {
        return new FichaCve(doc, "https://nvd.nist.gov/vuln/detail/" + cve,
                new DatosCve(cve, publicada == null ? null : LocalDateTime.parse(publicada),
                        modificada == null ? null : LocalDateTime.parse(modificada)));
    }

    @Test
    void comparaFechasConSqlRealYConservaDesconocidos() {
        var catalogo = nuevo();
        catalogo.guardar(ficha("a", "CVE-2021-10000", "2021-12-31T23:59:59", "2022-01-02T00:00:00"));
        catalogo.guardar(ficha("b", "CVE-2022-10000", "2022-01-01T00:00:00", "2022-01-03T12:00:00"));
        catalogo.guardar(ficha("c", "CVE-2023-10000", null, null));
        var servicio = new ServicioConsultasEstructuradas(interprete, catalogo);
        assertEquals(List.of("a"), servicio.consultar("CVE publicadas hasta 2021").idsDocumentos());
        assertEquals(List.of("b"), servicio.consultar("CVE publicadas después de 2021").idsDocumentos());
        assertEquals(List.of("a"), servicio.consultar("CVE modificadas antes de 2022-01-03").idsDocumentos());
        assertEquals(List.of("b", "a", "c"), servicio.consultar("CVE publicadas más recientes").idsDocumentos());
        assertTrue(servicio.consultar("Fecha de CVE-2023-10000").respuesta().contains("desconocida"));
        assertTrue(servicio.consultar("¿Cuántas CVE hay?").respuesta().contains("3"));
        assertTrue(servicio.consultar("Lista las CVE").respuesta().contains("https://nvd.nist.gov/"));
        assertTrue(servicio.consultar("Compará las fechas de CVE-2021-10000 y CVE-2024-10000")
                .respuesta().contains("Sin datos incorporados para CVE-2024-10000"));
        assertTrue(servicio.consultar("CVE publicadas después de 2025").respuesta().contains("No hay CVE"));
        assertFalse(servicio.consultar("CVE con CVSS mayor a 9").interpretada());
    }

    @Test
    void persisteReemplazaYAislaColecciones() {
        String url = "jdbc:h2:file:" + temporal.resolve("catalogo").toString().replace('\\', '/');
        var catalogo = new CatalogoCveSql(url, "primera");
        var otra = new CatalogoCveSql(url, "segunda");
        catalogo.guardar(ficha("doc", "CVE-2021-10000", "2021-01-01T00:00:00", null));
        otra.guardar(ficha("doc", "CVE-2022-10000", "2022-01-01T00:00:00", null));
        catalogo.guardar(ficha("doc", "CVE-2021-10000", "2021-02-01T00:00:00", null));
        var consulta = interprete.interpretar("Lista todas las CVE");
        var guardadas = new CatalogoCveSql(url, "primera").buscar(consulta);
        assertEquals(1, guardadas.size());
        assertEquals(LocalDateTime.parse("2021-02-01T00:00:00"), guardadas.get(0).datos().publicacion());
        catalogo.eliminarPorDocumento("doc");
        assertTrue(catalogo.buscar(consulta).isEmpty());
        assertEquals(1, otra.buscar(consulta).size());
    }

    @Test
    void parametrosNoSeConviertenEnSqlYFallosNoSePresentanComoAusencia() {
        var catalogo = nuevo();
        catalogo.guardar(ficha("doc", "CVE-2021-10000", null, null));
        var inyeccion = new ConsultaCve(List.of("' OR 1=1 --"), false, null, null, false, true, false);
        assertTrue(catalogo.buscar(inyeccion).isEmpty());
        var invalido = new CatalogoCveSql("jdbc:inexistente:prueba", "ciber");
        assertThrows(ExcepcionServicioExterno.class, () -> invalido.buscar(inyeccion));
        assertThrows(ExcepcionServicioExterno.class, () -> invalido.eliminarPorDocumento("doc"));
        assertThrows(ExcepcionServicioExterno.class,
                () -> invalido.guardar(ficha("doc", "CVE-2021-10000", null, null)));
        assertThrows(IllegalArgumentException.class, () -> new DatosCve("invalido", null, null));
        assertThrows(IllegalArgumentException.class, () -> new DatosCve(null, null, null));
    }
}
