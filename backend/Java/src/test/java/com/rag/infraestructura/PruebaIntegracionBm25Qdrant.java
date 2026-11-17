package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ServicioRecuperacionDocumental;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.GeneradorVectores;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "QDRANT_URL_PRUEBA", matches = ".+")
class PruebaIntegracionBm25Qdrant {
    @Test
    void indexaPuntosPreviosFiltraFusionaYReflejaUnaRecargaEnAmbasRamas() throws Exception {
        HttpUrl url = HttpUrl.get(System.getenv("QDRANT_URL_PRUEBA"));
        assertTrue(Set.of("localhost", "127.0.0.1", "::1").contains(url.host()),
                "La integración crea una colección efímera y requiere una instancia local aislada");
        String base = url.toString().replaceFirst("/$", "");
        String coleccion = "it_" + UUID.randomUUID().toString().substring(0, 8);
        var transporte = new OkHttpClient.Builder().callTimeout(Duration.ofSeconds(20)).build();
        var http = new ClienteHttp(transporte, new ObjectMapper());
        var sinBm25 = new ClienteQdrant(base, coleccion, 2, "Cosine", 0.2, false, 1.2, 0.75, 10, http);
        var conBm25 = new ClienteQdrant(base, coleccion, 2, "Cosine", 0.2, true, 1.2, 0.75, 10, http);
        float[] vector = {1, 0};
        var alcance = AlcanceDocumental.soloDocumentos(List.of("ilia"));
        assertEquals("1.20.0", http.obtenerJson(base, JsonNode.class).path("version").asText());

        sinBm25.inicializar();
        try {
            sinBm25.guardar(List.of(
                    fragmento("ilia", 0, "Defensa de derribos", 1, 0),
                    fragmento("ilia", 1, "Técnica de KO, BJJ y UFC", 0, 1),
                    fragmento("otro", 0, "Técnica de KO, KO y BJJ", 1, 0),
                    fragmento("ilia", 2, "de la y", 0, 1)));
            var baseVectorial = sinBm25.buscar(vector, 6, alcance.ids());

            conBm25.inicializar();
            conBm25.inicializar();
            assertEquals(baseVectorial, conBm25.buscar(vector, 6, alcance.ids()));

            for (String consulta : List.of("tecnica", "KO", "BJJ", "UFC")) {
                var resultados = conBm25.buscarLexico(consulta, 1, alcance.ids());
                assertEquals(1, resultados.size());
                assertEquals("Técnica de KO, BJJ y UFC", resultados.get(0).texto());
                assertTrue(resultados.get(0).puntuacion() > 0);
            }
            assertTrue(conBm25.buscarLexico("de la y", 6, alcance.ids()).isEmpty());
            assertTrue(conBm25.buscarLexico("xyzterm", 6, alcance.ids()).isEmpty());

            var generador = mock(GeneradorVectores.class);
            when(generador.generarVector("KO")).thenReturn(vector);
            var servicio = new ServicioRecuperacionDocumental(generador, conBm25,
                    ModoRecuperacion.HIBRIDA, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60);
            var resultado = servicio.recuperar("KO", 2, alcance);
            assertEquals(Set.of("Defensa de derribos", "Técnica de KO, BJJ y UFC"),
                    resultado.seleccionados().stream().map(FragmentoRecuperado::texto).collect(Collectors.toSet()));
            assertTrue(resultado.seleccionados().stream().allMatch(f -> f.idDocumento().equals("ilia")));

            conBm25.eliminarPorIdDocumento("ilia");
            conBm25.guardar(List.of(fragmento("ilia", 0, "Nueva defensa", 1, 0)));
            assertTrue(conBm25.buscarLexico("KO", 6, alcance.ids()).isEmpty());
            var actualizado = conBm25.buscar(vector, 6, alcance.ids());
            assertEquals(1, actualizado.size());
            assertEquals("Nueva defensa", actualizado.get(0).texto());
            assertEquals(baseVectorial.get(0).idPunto(), actualizado.get(0).idPunto());
            assertEquals("otro", conBm25.buscarLexico("KO", 1, List.of()).get(0).idDocumento());
        } finally {
            var solicitud = new Request.Builder().url(base + "/collections/" + coleccion).delete().build();
            try (var respuesta = transporte.newCall(solicitud).execute()) {
                assertTrue(respuesta.isSuccessful(), "No se pudo eliminar la colección efímera " + coleccion);
            }
        }
    }

    private FragmentoVectorizado fragmento(String idDocumento, int indice, String texto, float x, float y) {
        return new FragmentoVectorizado(
                new FragmentoDocumental(idDocumento, idDocumento + ".pdf", 1, indice, 0, texto.length(), texto),
                new float[]{x, y});
    }
}
