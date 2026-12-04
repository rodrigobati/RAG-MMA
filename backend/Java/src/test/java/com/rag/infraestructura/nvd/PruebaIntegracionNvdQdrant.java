package com.rag.infraestructura.nvd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ServicioIncorporacionDocumentos;
import com.rag.aplicacion.ServicioIngesta;
import com.rag.aplicacion.ServicioRecuperacionDocumental;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ClienteQdrant;
import com.rag.infraestructura.ClienteVectoresSemanticos;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Integración optativa: conserva una colección nueva y evidencias, sin tocar el corpus existente. */
@EnabledIfEnvironmentVariable(named = "RAG_INTEGRACION_NVD_QDRANT", matches = "true")
class PruebaIntegracionNvdQdrant {

    private ObjectMapper json = new ObjectMapper();

    @Test
    void incorporaUnCveRealYLoRecuperaDesdeUnaColeccionNueva() throws Exception {
        String cve = System.getenv().getOrDefault("RAG_NVD_CVE", "CVE-2021-44224");
        String base = urlLocal(System.getenv().getOrDefault("RAG_NVD_QDRANT_URL", "http://localhost:6333"));
        String urlVectores = urlLocal(System.getenv().getOrDefault("RAG_NVD_VECTORES_URL",
                "http://localhost:9000/generar-vectores"));
        String coleccion = "it_nvd_" + UUID.randomUUID().toString().replace("-", "");
        Path evidencia = Path.of(System.getenv().getOrDefault("RAG_NVD_EVIDENCIA",
                "target/integracion-nvd-qdrant/" + coleccion)).toAbsolutePath().normalize();
        Files.createDirectories(evidencia);
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("inicioUtc", Instant.now().toString());
        resultado.put("estado", "iniciada");
        resultado.put("cve", cve);
        resultado.put("coleccion", coleccion);
        resultado.put("qdrantUrl", base);
        resultado.put("vectoresUrl", urlVectores);
        resultado.put("modoRecuperacion", "VECTORIAL");
        resultado.put("k", 3);
        resultado.put("umbralCoseno", 0.2);
        resultado.put("parametrosIngesta", Map.of("tamanioLote", 8, "tamanioFragmento", 600, "solapamiento", 50));
        registrarCodigo(resultado);
        OkHttpClient transporte = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(15))
                .readTimeout(Duration.ofSeconds(60))
                .callTimeout(Duration.ofSeconds(90)).build();
        ClienteHttp http = new ClienteHttp(transporte, json);
        try {
            JsonNode version = http.obtenerJson(base, JsonNode.class);
            resultado.put("qdrantVersion", version.path("version").asText());
            JsonNode anteriores = http.obtenerJson(base + "/collections", JsonNode.class);
            guardar(evidencia.resolve("colecciones-antes.json"), anteriores);
            List<String> nombresAnteriores = nombresColecciones(anteriores);
            assertFalse(nombresAnteriores.contains(coleccion), "La colección debe ser nueva");

            ClienteVectoresSemanticos vectores = new ClienteVectoresSemanticos(urlVectores, http);
            float[] control = vectores.generarVector(cve);
            assertEquals(384, control.length, "La prueba requiere el modelo de 384 dimensiones del proyecto");
            for (float valor : control) {
                assertTrue(Float.isFinite(valor), "El servicio vectorial debe devolver valores finitos");
            }
            resultado.put("dimensionesVectores", control.length);
            ClienteQdrant almacen = new ClienteQdrant(base, coleccion, control.length, "Cosine", 0.2,
                    false, 1.2, 0.75, 10, http);
            almacen.inicializar();
            FuenteNvd nvd = new FuenteNvd(http,
                    "https://services.nvd.nist.gov/rest/json/cves/2.0?resultsPerPage=1");
            List<DocumentoFuente> documentosObtenidos = new ArrayList<>();
            Fuente conEvidencia = identificador -> {
                Optional<DocumentoFuente> documento = nvd.obtenerDocumento(identificador);
                if (documento.isPresent()) {
                    DocumentoFuente obtenido = documento.get();
                    documentosObtenidos.add(obtenido);
                    Files.writeString(evidencia.resolve("registro-nvd.json"), obtenido.contenido(), StandardCharsets.UTF_8);
                }
                return documento;
            };
            ServicioIngesta ingesta = new ServicioIngesta(vectores, almacen, new ParametrosIngesta(8, 600, 50), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
            String idDocumento = new ServicioIncorporacionDocumentos(conEvidencia, ingesta)
                    .incorporar(cve).orElseThrow(() -> new AssertionError("NVD no devolvió el CVE solicitado"));
            DocumentoFuente documento = documentosObtenidos.get(0);
            assertEquals(cve, json.readTree(documento.contenido()).path("id").asText());
            resultado.put("idDocumento", idDocumento);
            resultado.put("referencia", documento.referencia());
            resultado.put("longitudContenido", documento.contenido().length());
            resultado.put("sha256Contenido", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(documento.contenido().getBytes(StandardCharsets.UTF_8))));

            JsonNode puntos = http.enviarPostJson(base + "/collections/" + coleccion + "/points/scroll",
                    Map.of("limit", 256, "with_payload", true, "with_vector", false), JsonNode.class);
            guardar(evidencia.resolve("puntos-qdrant.json"), puntos);
            JsonNode registros = puntos.path("result").path("points");
            assertTrue(registros.isArray() && !registros.isEmpty(), "Deben existir fragmentos persistidos");
            assertTrue(puntos.path("result").path("next_page_offset").isNull(),
                    "La comprobación debe incluir todos los fragmentos de esta colección");
            validarContenidoPersistido(documento, idDocumento, registros);
            resultado.put("fragmentosPersistidos", registros.size());

            String pregunta = cve + " Apache HTTP Server vulnerability affected versions";
            ServicioRecuperacionDocumental recuperacion = new ServicioRecuperacionDocumental(vectores, almacen,
                    ModoRecuperacion.VECTORIAL, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60);
            var recuperados = recuperacion.recuperar(pregunta, 3,
                    AlcanceDocumental.soloDocumentos(List.of(idDocumento)));
            guardar(evidencia.resolve("recuperacion.json"), recuperados);
            assertFalse(recuperados.seleccionados().isEmpty(), "La consulta debe recuperar el registro indexado");
            for (var fragmento : recuperados.seleccionados()) {
                assertEquals(idDocumento, fragmento.idDocumento());
                assertEquals(documento.referencia(), fragmento.nombreFuente());
                assertNull(fragmento.pagina());
            }
            resultado.put("consulta", pregunta);
            resultado.put("fragmentosRecuperados", recuperados.seleccionados().size());

            guardar(evidencia.resolve("coleccion-despues.json"),
                    http.obtenerJson(base + "/collections/" + coleccion, JsonNode.class));
            JsonNode posteriores = http.obtenerJson(base + "/collections", JsonNode.class);
            guardar(evidencia.resolve("colecciones-despues.json"), posteriores);
            assertTrue(nombresColecciones(posteriores).containsAll(nombresAnteriores),
                    "Las colecciones anteriores deben conservarse");
            resultado.put("coleccionesAnterioresConservadas", true);
            resultado.put("estado", "correcta");
            System.out.println("Integración NVD/Qdrant correcta: " + coleccion + ", documento " + idDocumento
                    + ", fragmentos " + registros.size());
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
        assertTrue(Set.of("localhost", "127.0.0.1", "::1").contains(url.host()),
                "La prueba requiere Qdrant y vectores locales");
        return url.toString().replaceFirst("/+$", "");
    }

    private List<String> nombresColecciones(JsonNode respuesta) {
        JsonNode colecciones = respuesta.path("result").path("collections");
        assertTrue(colecciones.isArray(), "Qdrant debe informar sus colecciones");
        List<String> nombres = new ArrayList<>();
        colecciones.forEach(coleccion -> nombres.add(coleccion.path("name").asText()));
        return nombres;
    }

    private void validarContenidoPersistido(DocumentoFuente documento, String idDocumento, JsonNode registros) {
        boolean[] cubiertos = new boolean[documento.contenido().length()];
        for (JsonNode registro : registros) {
            JsonNode carga = registro.path("payload");
            assertEquals(idDocumento, carga.path("doc_id").asText());
            assertEquals(documento.referencia(), carga.path("source_name").asText());
            assertTrue(carga.path("page").isNull());
            int inicio = carga.path("char_start").asInt(-1);
            int fin = carga.path("char_end").asInt(-1);
            assertTrue(inicio >= 0 && fin > inicio && fin <= cubiertos.length);
            assertEquals(documento.contenido().substring(inicio, fin).trim(), carga.path("text").asText());
            for (int indice = inicio; indice < fin; indice++) {
                cubiertos[indice] = true;
            }
        }
        for (int indice = 0; indice < cubiertos.length; indice++) {
            assertTrue(cubiertos[indice] || Character.isWhitespace(documento.contenido().charAt(indice)),
                    "No deben perderse caracteres de contenido entre fragmentos");
        }
    }

    private void registrarCodigo(Map<String, Object> resultado) throws Exception {
        Map<String, String> hashes = new LinkedHashMap<>();
        for (String archivo : List.of("aplicacion/ServicioIncorporacionDocumentos.java",
                "aplicacion/ServicioIngesta.java", "aplicacion/ServicioRecuperacionDocumental.java",
                "infraestructura/nvd/FuenteNvd.java", "infraestructura/ClienteQdrant.java",
                "infraestructura/ClienteVectoresSemanticos.java", "infraestructura/ClienteHttp.java")) {
            Path ruta = Path.of("src/main/java/com/rag").resolve(archivo);
            hashes.put(archivo, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(ruta))));
        }
        resultado.put("sha256Codigo", hashes);
    }

    private void guardar(Path ruta, Object valor) throws Exception {
        json.writerWithDefaultPrettyPrinter().writeValue(ruta.toFile(), valor);
    }
}
