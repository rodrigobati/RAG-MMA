package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.InterpreteConsultasCve;
import com.rag.aplicacion.OrquestadorConsultas;
import com.rag.aplicacion.ServicioClasificacionConsultas;
import com.rag.aplicacion.ServicioConsultaDocumental;
import com.rag.aplicacion.ServicioConsultasEstructuradas;
import com.rag.aplicacion.ServicioIngesta;
import com.rag.aplicacion.ServicioRecuperacionDocumental;
import com.rag.aplicacion.ValidadorRespuestaDocumental;
import com.rag.aplicacion.modelo.DatosCve;
import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.TipoConsulta;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.SolicitudConsulta;
import com.rag.error.ManejadorGlobalExcepciones;
import com.rag.presentacion.ControladorRag;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** SQL, Qdrant y vectores reales. Datos sintéticos y generación sustituida; sin solicitudes a NVD. */
@EnabledIfEnvironmentVariable(named = "RAG_TIPOS_QDRANT_REAL", matches = "true")
class PruebaIntegracionTiposConsultaQdrant {
    @TempDir
    Path temporal;

    @Test
    void recorreTiposYModosConDatosAisladosYConservaLasColeccionesAnteriores() throws Exception {
        String base = urlLocal(System.getenv().getOrDefault("QDRANT_URL_PRUEBA", "http://localhost:6333"));
        String urlVectores = urlLocal(System.getenv().getOrDefault("RAG_TIPOS_VECTORES_URL",
                "http://localhost:9000/generar-vectores"));
        String coleccion = "it_tipos_" + UUID.randomUUID().toString().replace("-", "");
        var json = new ObjectMapper();
        var transporte = new OkHttpClient.Builder().callTimeout(Duration.ofSeconds(60))
                .readTimeout(Duration.ofSeconds(45)).build();
        var http = new ClienteHttp(transporte, json);
        var almacen = spy(new ClienteQdrant(base, coleccion, 384, "Cosine", 0.2, true, 1.2, 0.75, 10, http));
        var vectores = spy(new ClienteVectoresSemanticos(urlVectores, http));
        var catalogo = new CatalogoCveSql("jdbc:h2:file:"
                + temporal.resolve("catalogo").toString().replace('\\', '/'), coleccion);
        var ingesta = new ServicioIngesta(vectores, almacen, new ParametrosIngesta(8, 600, 50), catalogo);
        var modelo = mock(ModeloLenguaje.class);
        when(modelo.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("El registro sintético documenta análisis TLS. [C1]"));
        var interprete = new InterpreteConsultasCve();
        var documental = new ServicioConsultaDocumental(new ServicioRecuperacionDocumental(vectores, almacen,
                ModoRecuperacion.VECTORIAL, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60),
                modelo, new ValidadorRespuestaDocumental());
        var orquestador = new OrquestadorConsultas(new ServicioClasificacionConsultas(interprete), documental,
                new ServicioConsultasEstructuradas(interprete, catalogo),
                new com.rag.aplicacion.ServicioAlcanceDocumental(interprete, catalogo, almacen));
        var mvc = MockMvcBuilders.standaloneSetup(new ControladorRag(ingesta, orquestador, almacen))
                .setControllerAdvice(new ManejadorGlobalExcepciones()).build();
        List<String> coleccionesAntes = colecciones(http, base);
        List<Map<String, Object>> casos = new ArrayList<>();
        Map<String, Object> evidencia = new LinkedHashMap<>();
        evidencia.put("inicioUtc", Instant.now().toString());
        evidencia.put("coleccionTemporal", coleccion);
        evidencia.put("versionQdrant", http.obtenerJson(base, JsonNode.class).path("version").asText());
        evidencia.put("limite", "Datos sintéticos y LLM sustituido. Qdrant, H2 y servicio vectorial locales reales.");
        evidencia.put("coleccionesAntes", coleccionesAntes);
        evidencia.put("casos", casos);
        try {
            almacen.inicializar();
            String anterior = ingesta.ingerirDocumento(documento("CVE-2020-12345", "2020-01-01T00:00:00"));
            String seleccionado = ingesta.ingerirDocumento(documento("CVE-2026-12345", "2026-01-01T00:00:00"));
            evidencia.put("documentos", Map.of("anteriorAlFiltro", anterior, "seleccionadoPorFecha", seleccionado));
            assertEquals(2, http.obtenerJson(base + "/collections/" + coleccion, JsonNode.class)
                    .path("result").path("points_count").asInt());
            for (TipoConsulta tipo : TipoConsulta.values()) {
                String pregunta = tipo == TipoConsulta.SEMANTICA ? "¿Qué análisis TLS describen los documentos?"
                        : tipo == TipoConsulta.ESTRUCTURADA ? "¿Qué CVE se publicaron después de 2021?"
                        : "Explicá el análisis TLS de las CVE publicadas después de 2021";
                for (ModoRecuperacion modo : ModoRecuperacion.values()) {
                    clearInvocations(almacen, vectores, modelo);
                    JsonNode respuesta = consultar(mvc, json, new SolicitudConsulta(pregunta, 6, tipo, modo));
                    casos.add(Map.of("pregunta", pregunta, "tipo", tipo.name(), "modoSolicitado", modo.name(),
                            "respuesta", respuesta));
                    assertEquals(tipo.name(), respuesta.path("tipoConsulta").asText());
                    if (tipo == TipoConsulta.ESTRUCTURADA) {
                        assertFalse(respuesta.has("recuperacion"));
                        assertTrue(respuesta.path("respuesta").asText().contains("CVE-2026-12345"));
                        assertFalse(respuesta.path("respuesta").asText().contains("CVE-2020-12345"));
                        verifyNoInteractions(almacen, vectores, modelo);
                    } else {
                        assertEquals(modo.name(), respuesta.path("recuperacion").path("modo").asText());
                        assertFalse(respuesta.path("citas").isEmpty(), "No se recuperó evidencia en " + tipo + "/" + modo);
                        for (JsonNode cita : respuesta.path("citas")) {
                            assertTrue(Set.of(anterior, seleccionado).contains(cita.path("id_documento").asText()));
                            if (tipo == TipoConsulta.ESTRUCTURADA_SEMANTICA) {
                                assertEquals(seleccionado, cita.path("id_documento").asText());
                            }
                        }
                        if (modo == ModoRecuperacion.LEXICA) {
                            verifyNoInteractions(vectores);
                        }
                    }
                }
            }
            clearInvocations(almacen, vectores, modelo);
            String preguntaVacia = "Explicá el análisis TLS de las CVE publicadas después de 2090";
            JsonNode vacia = consultar(mvc, json, new SolicitudConsulta(preguntaVacia, 6));
            assertEquals(TipoConsulta.ESTRUCTURADA_SEMANTICA.name(), vacia.path("tipoConsulta").asText());
            assertTrue(vacia.path("citas").isEmpty());
            assertFalse(vacia.has("recuperacion"));
            verifyNoInteractions(almacen, vectores, modelo);
            evidencia.put("controlSinCoincidencias", Map.of("pregunta", preguntaVacia, "respuesta", vacia));
            assertEquals(2, http.obtenerJson(base + "/collections/" + coleccion, JsonNode.class)
                    .path("result").path("points_count").asInt());
            evidencia.put("comprobacionesCorrectas", true);
        } catch (Exception | AssertionError error) {
            evidencia.put("comprobacionesCorrectas", false);
            evidencia.put("error", error.toString());
            throw error;
        } finally {
            var peticion = new Request.Builder().url(base + "/collections/" + coleccion).delete().build();
            try (var respuesta = transporte.newCall(peticion).execute()) {
                evidencia.put("coleccionTemporalEliminada", respuesta.isSuccessful());
                assertTrue(respuesta.isSuccessful(), "No se pudo eliminar la colección temporal " + coleccion);
            } finally {
                evidencia.put("finUtc", Instant.now().toString());
                evidencia.put("coleccionesDespues", colecciones(http, base));
                Path destino = Path.of(System.getenv().getOrDefault("RAG_TIPOS_EVIDENCIA",
                        "target/integracion-tipos-qdrant"));
                Files.createDirectories(destino);
                json.writerWithDefaultPrettyPrinter().writeValue(destino.resolve("resultado.json").toFile(), evidencia);
            }
            assertEquals(coleccionesAntes, colecciones(http, base));
        }
    }

    private DocumentoFuente documento(String identificador, String publicacion) {
        return new DocumentoFuente(identificador,
                "Registro sintético " + identificador + ". Análisis TLS de una vulnerabilidad de prueba. "
                        + "El documento describe análisis TLS; no representa una vulnerabilidad real.",
                "https://example.invalid/prueba/" + identificador,
                new DatosCve(identificador, LocalDateTime.parse(publicacion), null));
    }

    private JsonNode consultar(MockMvc mvc, ObjectMapper json, SolicitudConsulta solicitud) throws Exception {
        String respuesta = mvc.perform(post("/consultar").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(solicitud))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return json.readTree(respuesta);
    }

    private String urlLocal(String valor) {
        HttpUrl url = HttpUrl.get(valor);
        assertTrue(Set.of("localhost", "127.0.0.1", "::1").contains(url.host()), "Se requiere un servicio local");
        return url.toString().replaceFirst("/$", "");
    }

    private List<String> colecciones(ClienteHttp http, String base) throws Exception {
        List<String> nombres = new ArrayList<>();
        for (JsonNode coleccion : http.obtenerJson(base + "/collections", JsonNode.class)
                .path("result").path("collections")) {
            nombres.add(coleccion.path("name").asText());
        }
        return nombres.stream().sorted().toList();
    }
}
