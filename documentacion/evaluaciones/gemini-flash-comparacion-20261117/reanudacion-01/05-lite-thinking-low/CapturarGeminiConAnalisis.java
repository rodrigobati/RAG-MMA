import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ValidadorRespuestaDocumental;
import com.rag.dto.Cita;
import com.rag.infraestructura.gemini.ClienteGemini;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import okhttp3.Headers;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import okio.Buffer;

/** Una generación con el adaptador original; captura HTTP sin credenciales ni cambios de mensaje. */
public class CapturarGeminiConAnalisis {
    private static final Path CARPETA = Path.of("/experimento");
    private static final ObjectMapper JSON = new ObjectMapper();

    public static void main(String[] args) throws Exception {
        if (Files.exists(CARPETA.resolve("inicio.json")) || Files.exists(CARPETA.resolve("ejecucion.json"))) {
            throw new IllegalStateException("Ya existe un intento; no se sobrescribe ni se reintenta.");
        }
        String clave = System.getenv("GEMINI_API_KEY").strip();
        String modelo = System.getenv("GEMINI_MODEL");
        String esperado = JSON.readTree(CARPETA.resolve("preparacion.json").toFile()).path("modelo").asText();
        if (!esperado.equals(modelo)) throw new IllegalStateException("El modelo difiere del control.");
        String instruccion = Files.readString(CARPETA.resolve("prompt-reducido-3.txt"), StandardCharsets.UTF_8);
        if (clave.isEmpty() || instruccion.contains(clave)) {
            throw new IllegalStateException("La clave falta o aparece en el mensaje: no se realiza la captura.");
        }
        AtomicInteger intercambios = new AtomicInteger();
        OkHttpClient transporte = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30)).readTimeout(Duration.ofSeconds(120))
                .writeTimeout(Duration.ofSeconds(30))
                .addNetworkInterceptor(cadena -> {
                    int numero = intercambios.incrementAndGet();
                    if (numero != 1) throw new IOException("El diagnóstico permite un único intercambio HTTP.");
                    var solicitudOriginal = cadena.request();
                    Buffer cuerpoOriginal = new Buffer();
                    solicitudOriginal.body().writeTo(cuerpoOriginal);
                    var objeto = (com.fasterxml.jackson.databind.node.ObjectNode) JSON.readTree(cuerpoOriginal.readByteArray());
                    objeto.putObject("generation_config").put("thinking_level", "low");
                    byte[] configurado = JSON.writeValueAsBytes(objeto);
                    var solicitud = solicitudOriginal.newBuilder()
                            .post(okhttp3.RequestBody.create(configurado, okhttp3.MediaType.get("application/json; charset=utf-8")))
                            .header("Content-Length", String.valueOf(configurado.length)).build();
                    if (solicitud.body() == null || solicitud.body().isOneShot() || solicitud.body().isDuplex()) {
                        throw new IOException("El cuerpo no permite una copia de diagnóstico.");
                    }
                    Buffer copia = new Buffer();
                    solicitud.body().writeTo(copia);
                    byte[] bytesSolicitud = copia.readByteArray();
                    String textoSolicitud = new String(bytesSolicitud, StandardCharsets.UTF_8);
                    if (textoSolicitud.contains(clave)) throw new IOException("La solicitud contiene una credencial.");
                    Files.write(CARPETA.resolve("solicitud-http-cuerpo.json"), bytesSolicitud);
                    guardar("solicitud-http.json", Map.of(
                            "intercambio", numero, "metodo", solicitud.method(), "url", solicitud.url().toString(),
                            "cabeceras", cabecerasSeguras(solicitud.headers(), clave),
                            "bytes_cuerpo", bytesSolicitud.length, "sha256_cuerpo", sha256(bytesSolicitud)));

                    var respuesta = cadena.proceed(solicitud);
                    ResponseBody cuerpo = respuesta.body();
                    byte[] originales = cuerpo == null ? new byte[0] : cuerpo.bytes();
                    String codificacion = respuesta.header("Content-Encoding", "identity");
                    byte[] decodificados = originales;
                    if ("gzip".equalsIgnoreCase(codificacion)) {
                        try (var gzip = new GZIPInputStream(new ByteArrayInputStream(originales))) {
                            decodificados = gzip.readAllBytes();
                        }
                    }
                    String textoRespuesta = new String(decodificados, StandardCharsets.UTF_8);
                    String textoSeguro = ocultar(textoRespuesta, clave);
                    Files.writeString(CARPETA.resolve("respuesta-http-cuerpo.txt"), textoSeguro, StandardCharsets.UTF_8);
                    var detalle = new LinkedHashMap<String, Object>();
                    detalle.put("estado", respuesta.code());
                    detalle.put("protocolo", respuesta.protocol().toString());
                    detalle.put("cabeceras", cabecerasSeguras(respuesta.headers(), clave));
                    detalle.put("codificacion_transporte", codificacion);
                    detalle.put("bytes_cuerpo_transporte", originales.length);
                    detalle.put("bytes_cuerpo_descomprimido", decodificados.length);
                    detalle.put("sha256_cuerpo_transporte", sha256(originales));
                    detalle.put("sha256_cuerpo_descomprimido", sha256(decodificados));
                    detalle.put("credencial_ocultada_en_cuerpo", !textoSeguro.equals(textoRespuesta));
                    detalle.put("cuerpo_original_devuelto_al_adaptador_sin_cambios", true);
                    guardar("respuesta-http.json", detalle);
                    // Se repone el mismo cuerpo codificado; OkHttp conserva su descompresión normal.
                    return cuerpo == null ? respuesta : respuesta.newBuilder()
                            .body(ResponseBody.create(originales, cuerpo.contentType())).build();
                }).build();
        ClienteGemini cliente = new ClienteGemini(transporte, JSON, modelo, clave);
        var ejecucion = new LinkedHashMap<String, Object>();
        ejecucion.put("fecha", OffsetDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")).toString());
        ejecucion.put("modelo", modelo);
        ejecucion.put("llamadas_generacion", 1);
        guardar("inicio.json", ejecucion);
        long inicio = System.nanoTime();
        try {
            var respuesta = cliente.generarRespuesta(instruccion);
            Files.writeString(CARPETA.resolve("respuesta-adaptador.txt"), ocultar(respuesta.contenido(), clave), StandardCharsets.UTF_8);
            var citas = new ArrayList<Cita>();
            for (var pasaje : JSON.readTree(CARPETA.resolve("contexto-seleccionado.json").toFile())) {
                citas.add(new Cita(pasaje.path("id").asText(), null, null, null, null,
                        null, null, null, null, 0, null));
            }
            var validacion = new ValidadorRespuestaDocumental().validar(respuesta.contenido().trim(), citas);
            guardar("validacion.json", Map.of(
                    "tipo_comprobacion", "Formato y referencias; no comprueba respaldo semántico",
                    "verificable_segun_codigo", validacion.verificable(),
                    "texto_aceptado", validacion.respuesta(),
                    "referencias_aceptadas", validacion.citas().stream().map(Cita::id).toList(),
                    "abstencion_literal", respuesta.contenido().trim().equals("No hay información suficiente en los documentos proporcionados.")));
            ejecucion.put("completada", true);
        } catch (Exception error) {
            ejecucion.put("completada", false);
            ejecucion.put("tipo_error", error.getClass().getSimpleName());
            ejecucion.put("mensaje", ocultar(String.valueOf(error.getMessage()), clave));
        }
        ejecucion.put("intercambios_http_observados", intercambios.get());
        ejecucion.put("segundos_tramo_medido", (System.nanoTime() - inicio) / 1_000_000_000.0);
        guardar("ejecucion.json", ejecucion);
        System.out.println(JSON.writeValueAsString(ejecucion));
        if (!Boolean.TRUE.equals(ejecucion.get("completada"))) {
            throw new IllegalStateException("La generación no se completó; consultar los archivos capturados.");
        }
    }

    private static Map<String, List<String>> cabecerasSeguras(Headers cabeceras, String clave) {
        var salida = new LinkedHashMap<String, List<String>>();
        for (String nombre : cabeceras.names()) {
            boolean sensible = List.of("authorization", "proxy-authorization", "x-goog-api-key", "x-api-key", "cookie", "set-cookie")
                    .contains(nombre.toLowerCase(Locale.ROOT));
            salida.put(nombre, sensible ? List.of("[OCULTA]")
                    : cabeceras.values(nombre).stream().map(valor -> ocultar(valor, clave)).toList());
        }
        return salida;
    }

    private static String ocultar(String texto, String clave) {
        return texto.replace(clave, "[OCULTA]");
    }

    private static String sha256(byte[] contenido) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (Exception error) {
            throw new IllegalStateException("No se pudo calcular el hash del intercambio.");
        }
    }

    private static void guardar(String nombre, Object datos) throws IOException {
        JSON.writerWithDefaultPrettyPrinter().writeValue(CARPETA.resolve(nombre).toFile(), datos);
    }
}
