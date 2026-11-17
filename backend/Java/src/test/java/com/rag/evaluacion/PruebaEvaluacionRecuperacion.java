package com.rag.evaluacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.rag.aplicacion.ServicioRecuperacionDocumental;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.ResultadoRecuperacion;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ClienteQdrant;
import com.rag.infraestructura.ClienteVectoresSemanticos;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RAG_EVALUACION_ARCHIVO", matches = ".+")
class PruebaEvaluacionRecuperacion {
    private final ObjectMapper json = new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
    private final ClienteHttp http = new ClienteHttp(
            new OkHttpClient.Builder().callTimeout(Duration.ofSeconds(120)).build(), json);

    @Test
    void comparaLasTresModalidadesSobreUnaColeccionCongelada() throws Exception {
        Path archivo = Path.of(System.getenv("RAG_EVALUACION_ARCHIVO"));
        var entrada = json.readValue(archivo.toFile(), Entrada.class);
        var a = entrada.ajustes();
        validarEntrada(entrada);

        String base = System.getenv().getOrDefault("QDRANT_HOST", "http://localhost:6333").replaceFirst("/$", "");
        String urlColeccion = base + "/collections/" + a.coleccion();
        String version = http.obtenerJson(base, JsonNode.class).path("version").asText();
        assertFalse(version.isBlank(), "No se pudo identificar la versión de Qdrant");
        JsonNode infoAntes = informacionPreparada(urlColeccion);
        Corpus corpus = identificarCorpus(urlColeccion);
        validarJuicios(entrada.preguntas(), corpus);

        var almacen = new ClienteQdrant(base, a.coleccion(), a.dimensiones(), "Cosine", a.umbralDenso(),
                true, a.saturacionBm25(), a.normalizacionBm25(), a.tiempoQdrantSegundos(), http);
        almacen.inicializar();
        var vectores = new ClienteVectoresSemanticos(System.getenv().getOrDefault(
                "URL_VECTORES", "http://localhost:9000/generar-vectores"), http);
        var resultados = new LinkedHashMap<String, Object>();
        boolean huboFallo = false;

        for (var modo : ModoRecuperacion.values()) {
            var servicio = new ServicioRecuperacionDocumental(vectores, almacen, modo, TipoPuntuacion.SIMILITUD_COSENO,
                    a.limiteVectorial(), a.limiteLexico(), a.constanteRrf());
            var filas = new ArrayList<Fila>();
            for (var pregunta : entrada.preguntas()) {
                filas.add(evaluar(servicio, a.k(), pregunta));
            }
            huboFallo |= filas.stream().anyMatch(fila -> fila.error() != null);
            var resumen = new LinkedHashMap<String, Resumen>();
            resumen.put("total", resumir(filas));
            for (var tipo : TipoPregunta.values()) {
                resumen.put(tipo.name(), resumir(filas.stream().filter(f -> f.tipo() == tipo).toList()));
            }
            resultados.put(modo.name(), Map.of("resumen", resumen, "preguntas", filas));
        }

        JsonNode infoDespues = informacionPreparada(urlColeccion);
        boolean estable = corpus.sha256().equals(identificarCorpus(urlColeccion).sha256())
                && infoAntes.path("payload_schema").equals(infoDespues.path("payload_schema"));
        var salida = Path.of("target", "evaluacion-recuperacion-" + Instant.now().toEpochMilli() + ".json");
        json.writerWithDefaultPrettyPrinter().writeValue(salida.toFile(), Map.of(
                "entrada", entrada, "versionQdrant", version, "puntos", corpus.documentoPorPunto().size(),
                "huellaColeccionSha256", corpus.sha256(), "coleccionEstable", estable,
                "configuracionQdrant", infoAntes.path("config"),
                "indiceText", infoAntes.at("/payload_schema/text"), "modos", resultados));
        System.out.println("Informe de recuperación: " + salida.toAbsolutePath());
        assertTrue(estable, "El corpus o el índice cambiaron durante la comparación");
        assertFalse(huboFallo, "Hay consultas fallidas. Revise el informe generado");
    }

    private JsonNode informacionPreparada(String urlColeccion) throws Exception {
        JsonNode info = http.obtenerJson(urlColeccion, JsonNode.class).path("result");
        assertEquals("green", info.path("status").asText(), "La colección debe estar lista antes de medir");
        assertEquals("bm25", info.at("/payload_schema/text/params/scoring/type").asText(),
                "Prepare el índice BM25 mediante /inicializar antes de medir");
        return info;
    }

    private Corpus identificarCorpus(String urlColeccion) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        Map<String, String> documentos = new HashMap<>();
        Map<String, Object> consulta = new HashMap<>(Map.of("limit", 128, "with_payload", true, "with_vector", true));
        JsonNode siguiente;
        do {
            var pagina = http.enviarPostJson(urlColeccion + "/points/scroll", consulta, JsonNode.class).path("result");
            assertTrue(pagina.path("points").isArray(), "Qdrant devolvió una página sin puntos");
            for (var punto : pagina.path("points")) {
                String id = punto.path("id").asText();
                String doc = punto.at("/payload/doc_id").asText();
                assertFalse(id.isBlank() || doc.isBlank(), "Se encontró un punto sin identidad");
                assertTrue(punto.at("/payload/text").isTextual(), "El punto " + id + " no tiene texto");
                assertTrue(punto.path("vector").isArray(), "El punto " + id + " no tiene vector denso");
                assertTrue(documentos.put(id, doc) == null, "Punto repetido en el corpus " + id);
                digest.update(json.writeValueAsBytes(json.convertValue(punto, Object.class)));
                digest.update((byte) '\n');
            }
            siguiente = pagina.path("next_page_offset");
            consulta.put("offset", siguiente);
        } while (!siguiente.isMissingNode() && !siguiente.isNull());
        assertFalse(documentos.isEmpty(), "La colección de evaluación está vacía");
        return new Corpus(HexFormat.of().formatHex(digest.digest()), documentos);
    }

    private void validarEntrada(Entrada e) {
        assertFalse(e.revisionCodigo().isBlank() || e.revisionCorpus().isBlank()
                || e.modeloVectorial().isBlank() || e.fragmentacion().isBlank(),
                "Registre código, corpus, modelo y fragmentación");
        assertTrue(e.fase() != null && !e.preguntas().isEmpty(), "Indique la fase y al menos una pregunta");
        var a = e.ajustes();
        assertTrue(a.coleccion().matches("[a-zA-Z0-9_-]+") && a.k() >= 1 && a.k() <= 15 && a.dimensiones() > 0);
        assertTrue(a.limiteVectorial() >= 15 && a.limiteVectorial() <= 200
                && a.limiteLexico() >= 15 && a.limiteLexico() <= 200 && a.constanteRrf() > 0);
        assertTrue(a.umbralDenso() >= 0 && a.umbralDenso() <= 1
                && a.saturacionBm25() >= 0 && a.saturacionBm25() <= Float.MAX_VALUE
                && a.normalizacionBm25() >= 0 && a.normalizacionBm25() <= 1
                && a.tiempoQdrantSegundos() >= 1 && a.tiempoQdrantSegundos() <= 120);
    }

    private void validarJuicios(List<Pregunta> preguntas, Corpus corpus) {
        Set<String> ids = new HashSet<>();
        for (var p : preguntas) {
            assertTrue(!p.id().isBlank() && ids.add(p.id()) && !p.texto().isBlank()
                    && p.texto().length() <= 1000 && p.tipo() != null, "Pregunta inválida o repetida");
            assertTrue(p.alcance().tipo() != AlcanceDocumental.Tipo.SIN_COINCIDENCIAS || p.relevantes().isEmpty(),
                    "Un alcance sin coincidencias no puede tener puntos relevantes");
            for (var id : p.relevantes()) {
                String doc = corpus.documentoPorPunto().get(id);
                assertTrue(doc != null && (p.alcance().ids().isEmpty() || p.alcance().ids().contains(doc)),
                        "Punto etiquetado inexistente o fuera del alcance: " + id);
            }
        }
    }

    private Fila evaluar(ServicioRecuperacionDocumental servicio, int k, Pregunta p) {
        boolean positiva = !p.relevantes().isEmpty();
        try {
            var resultado = servicio.recuperar(p.texto(), k, p.alcance());
            List<String> recuperados = resultado.seleccionados().stream().map(FragmentoRecuperado::idPunto).toList();
            long aciertos = recuperados.stream().distinct().filter(p.relevantes()::contains).count();
            double inverso = 0;
            for (int i = 0; i < recuperados.size(); i++) {
                if (p.relevantes().contains(recuperados.get(i))) {
                    inverso = 1.0 / (i + 1);
                    break;
                }
            }
            return new Fila(p.id(), p.tipo(), positiva ? (double) aciertos / p.relevantes().size() : null,
                    positiva ? inverso : null, resultado.seleccionados().size(),
                    resultado, null);
        } catch (Exception e) {
            Double metrica = positiva ? 0.0 : null;
            return new Fila(p.id(), p.tipo(), metrica, metrica, 0, null, e.getClass().getSimpleName());
        }
    }

    private Resumen resumir(List<Fila> filas) {
        var positivas = filas.stream().filter(f -> f.recallAtK() != null).toList();
        var negativas = filas.stream().filter(f -> f.recallAtK() == null).toList();
        return new Resumen(filas.size(), positivas.size(), negativas.size(),
                negativas.stream().filter(f -> f.error() == null && f.pasajes() > 0).count(),
                filas.stream().filter(f -> f.error() != null).count(),
                positivas.isEmpty() ? null : positivas.stream().mapToDouble(Fila::recallAtK).average().orElseThrow(),
                positivas.isEmpty() ? null : positivas.stream().mapToDouble(Fila::mrrAtK).average().orElseThrow());
    }

    enum Fase { AJUSTE, EVALUACION }
    enum TipoPregunta { LITERAL, PARAFRASIS, COMBINADA }

    record Entrada(String revisionCodigo, String revisionCorpus, String modeloVectorial, String fragmentacion,
                   Fase fase, Ajustes ajustes, List<Pregunta> preguntas) {
    }

    record Ajustes(String coleccion, int dimensiones, int k, int limiteVectorial, int limiteLexico,
                   int constanteRrf, double umbralDenso, double saturacionBm25, double normalizacionBm25,
                   int tiempoQdrantSegundos) {
    }

    record Pregunta(String id, TipoPregunta tipo, String texto, AlcanceDocumental alcance, Set<String> relevantes) {
    }

    record Corpus(String sha256, Map<String, String> documentoPorPunto) {
    }

    record Fila(String id, TipoPregunta tipo, Double recallAtK, Double mrrAtK, int pasajes,
                ResultadoRecuperacion recuperacion, String error) {
    }

    record Resumen(int preguntas, int positivas, int sinEvidencia, long sinEvidenciaConPasajes, long fallidas,
                   Double recallAtK, Double mrrAtK) {
    }
}
