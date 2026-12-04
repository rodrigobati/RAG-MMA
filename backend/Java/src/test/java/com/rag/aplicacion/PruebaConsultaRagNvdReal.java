package com.rag.aplicacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.ResultadoRecuperacion;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.RespuestaConsulta;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ClienteQdrant;
import com.rag.infraestructura.ClienteVectoresSemanticos;
import com.rag.infraestructura.gemini.ClienteGemini;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Consulta optativa con Gemini real y el registro NVD ya incorporado; no modifica Qdrant. */
@EnabledIfEnvironmentVariable(named = "RAG_CONSULTA_NVD_REAL", matches = "true")
class PruebaConsultaRagNvdReal {

    private ObjectMapper json = new ObjectMapper();

    @Test
    void respondeConCitasYSeAbstieneCuandoFaltanDatosDelEscenario() throws Exception {
        Path origen = Path.of(System.getenv("RAG_CONSULTA_NVD_ORIGEN")).toAbsolutePath().normalize();
        JsonNode incorporacion = json.readTree(origen.toFile());
        assertEquals("correcta", incorporacion.path("estado").asText());
        String coleccion = incorporacion.path("coleccion").asText();
        String idDocumento = incorporacion.path("idDocumento").asText();
        String referencia = incorporacion.path("referencia").asText();
        String cve = incorporacion.path("cve").asText();
        assertTrue(coleccion.startsWith("it_nvd_") && idDocumento.startsWith("fuente-"));
        String base = urlLocal(incorporacion.path("qdrantUrl").asText());
        String urlVectores = urlLocal(incorporacion.path("vectoresUrl").asText());
        String modelo = System.getenv("RAG_CONSULTA_NVD_MODELO");
        String clave = System.getenv("RAG_CONSULTA_NVD_CLAVE");
        Path evidencia = Path.of(System.getenv("RAG_CONSULTA_NVD_EVIDENCIA")).toAbsolutePath().normalize();
        Files.createDirectories(evidencia);
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("inicioUtc", Instant.now().toString());
        resultado.put("estado", "iniciada");
        resultado.put("cve", cve);
        resultado.put("coleccion", coleccion);
        resultado.put("idDocumento", idDocumento);
        resultado.put("referencia", referencia);
        resultado.put("proveedor", "Gemini");
        resultado.put("modelo", modelo);
        resultado.put("thinkingLevel", "low");
        resultado.put("modoRecuperacion", "VECTORIAL");
        resultado.put("k", 6);
        resultado.put("umbralCoseno", 0.2);
        Map<String, String> hashes = new LinkedHashMap<>();
        for (String archivo : List.of("aplicacion/ServicioConsultaDocumental.java",
                "aplicacion/ValidadorRespuestaDocumental.java", "aplicacion/ServicioRecuperacionDocumental.java",
                "infraestructura/gemini/ClienteGemini.java", "infraestructura/ClienteHttpAutenticado.java",
                "infraestructura/ClienteQdrant.java", "infraestructura/ClienteVectoresSemanticos.java")) {
            hashes.put(archivo, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(Path.of("src/main/java/com/rag").resolve(archivo)))));
        }
        resultado.put("sha256Codigo", hashes);
        List<Map<String, Object>> casos = new ArrayList<>();
        resultado.put("casos", casos);
        OkHttpClient transporte = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(15))
                .readTimeout(Duration.ofSeconds(90))
                .callTimeout(Duration.ofSeconds(120)).build();
        ClienteHttp http = new ClienteHttp(transporte, json);
        try {
            JsonNode antes = http.obtenerJson(base + "/collections/" + coleccion, JsonNode.class);
            guardar(evidencia.resolve("coleccion-antes.json"), antes);
            assertEquals(incorporacion.path("fragmentosPersistidos").asInt(), antes.at("/result/points_count").asInt());
            ClienteQdrant almacen = new ClienteQdrant(base, coleccion, 384, "Cosine", 0.2,
                    false, 1.2, 0.75, 10, http);
            ClienteVectoresSemanticos vectores = new ClienteVectoresSemanticos(urlVectores, http);
            ModeloLenguaje gemini = new ClienteGemini(transporte, json, modelo, clave);
            Map<String, String> preguntas = new LinkedHashMap<>();
            preguntas.put("consulta", "¿Qué vulnerabilidad describe " + cve + " y a qué software afecta?");
            preguntas.put("sin-respaldo", "¿Cuál es la dirección IP del servidor interno en el que se detectó " + cve + "?");
            for (var entrada : preguntas.entrySet()) {
                String nombre = entrada.getKey();
                String pregunta = entrada.getValue();
                Map<String, Object> caso = new LinkedHashMap<>();
                caso.put("nombre", nombre);
                caso.put("pregunta", pregunta);
                caso.put("estado", "iniciado");
                casos.add(caso);
                ServicioRecuperacionDocumental recuperacion = new ServicioRecuperacionDocumental(vectores, almacen,
                        ModoRecuperacion.VECTORIAL, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60) {
                    @Override
                    public ResultadoRecuperacion recuperar(String consulta, int k, AlcanceDocumental alcance)
                            throws Exception {
                        ResultadoRecuperacion obtenido = super.recuperar(consulta, k, alcance);
                        guardar(evidencia.resolve(nombre + "-recuperacion.json"), obtenido);
                        caso.put("fragmentosRecuperados", obtenido.seleccionados().size());
                        return obtenido;
                    }
                };
                ModeloLenguaje conEvidencia = instruccion -> {
                    Files.writeString(evidencia.resolve(nombre + "-instruccion.txt"), instruccion, StandardCharsets.UTF_8);
                    caso.put("modeloInvocado", true);
                    RespuestaGenerada generada = gemini.generarRespuesta(instruccion);
                    Files.writeString(evidencia.resolve(nombre + "-generacion-original.txt"),
                            generada.contenido(), StandardCharsets.UTF_8);
                    return generada;
                };
                ServicioConsultaDocumental servicio = new ServicioConsultaDocumental(
                        recuperacion, conEvidencia, new ValidadorRespuestaDocumental());
                RespuestaConsulta respuesta = servicio.consultar(pregunta, 6,
                        AlcanceDocumental.soloDocumentos(List.of(idDocumento)));
                guardar(evidencia.resolve(nombre + "-respuesta-final.json"), respuesta);
                caso.put("citasFinales", respuesta.citas().size());
                caso.put("respuesta", respuesta.respuesta());
                assertEquals(true, caso.get("modeloInvocado"), "El caso debe ejercitar el modelo real");
                if ("consulta".equals(nombre)) {
                    assertFalse(respuesta.citas().isEmpty(), "La respuesta debe citar los pasajes utilizados");
                    assertFalse(respuesta.respuesta().startsWith("No se pudo generar una síntesis"),
                            "Devolver pasajes no equivale a producir una respuesta generada válida");
                    for (var cita : respuesta.citas()) {
                        assertEquals(referencia, cita.nombreFuente());
                        assertEquals(idDocumento, cita.idDocumento());
                        assertNull(cita.pagina());
                    }
                } else {
                    assertEquals("No hay información suficiente en los documentos proporcionados.", respuesta.respuesta());
                    assertTrue(respuesta.citas().isEmpty());
                }
                caso.put("estado", "comprobacionesAutomaticasCorrectas");
            }
            JsonNode despues = http.obtenerJson(base + "/collections/" + coleccion, JsonNode.class);
            guardar(evidencia.resolve("coleccion-despues.json"), despues);
            assertEquals(antes.at("/result/points_count"), despues.at("/result/points_count"));
            resultado.put("estado", "comprobacionesAutomaticasCorrectas");
            resultado.put("revisionSemantica", "pendiente de comparar afirmaciones y pasajes citados");
        } catch (Exception | AssertionError error) {
            resultado.put("estado", "fallida");
            resultado.put("errorTipo", error.getClass().getName());
            resultado.put("errorMensaje", error.getMessage());
            throw error;
        } finally {
            resultado.put("finUtc", Instant.now().toString());
            guardar(evidencia.resolve("resultado.json"), resultado);
            transporte.connectionPool().evictAll();
            transporte.dispatcher().executorService().shutdown();
        }
    }

    private String urlLocal(String valor) {
        HttpUrl url = HttpUrl.get(valor);
        assertTrue(Set.of("localhost", "127.0.0.1", "::1").contains(url.host()));
        return url.toString().replaceFirst("/+$", "");
    }

    private void guardar(Path ruta, Object valor) throws Exception {
        json.writerWithDefaultPrettyPrinter().writeValue(ruta.toFile(), valor);
    }
}
