import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ValidadorRespuestaDocumental;
import com.rag.dto.Cita;
import com.rag.infraestructura.gemini.ClienteGemini;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import okhttp3.OkHttpClient;

/** Una llamada de generación al adaptador original; no inicia Spring ni consulta las bases. */
public class GenerarConContexto {
    public static void main(String[] args) throws Exception {
        Path carpeta = Path.of("/experimento");
        if (Files.exists(carpeta.resolve("ejecucion.json"))) {
            throw new IllegalStateException("La carpeta ya contiene una ejecución; no se sobrescribe");
        }
        ObjectMapper json = new ObjectMapper();
        String clave = System.getenv("GEMINI_API_KEY");
        String modelo = System.getenv("GEMINI_MODEL");
        String esperado = json.readTree(carpeta.resolve("preparacion.json").toFile()).path("modelo").asText();
        if (!esperado.equals(modelo)) throw new IllegalStateException("El modelo configurado difiere del control");
        OkHttpClient transporte = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30)).readTimeout(Duration.ofSeconds(120))
                .writeTimeout(Duration.ofSeconds(30))
                .addInterceptor(cadena -> {
                    var respuesta = cadena.proceed(cadena.request());
                    Files.writeString(carpeta.resolve("http.json"),
                            "{\"estado\":" + respuesta.code() + "}\n", StandardCharsets.UTF_8);
                    return respuesta;
                }).build();
        ClienteGemini cliente = new ClienteGemini(transporte, json, modelo, clave);
        String instruccion = Files.readString(carpeta.resolve("prompt-reducido-3.txt"), StandardCharsets.UTF_8);
        var ejecucion = new LinkedHashMap<String, Object>();
        ejecucion.put("fecha", OffsetDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")).toString());
        ejecucion.put("modelo", modelo);
        ejecucion.put("llamadas_generacion", 1);
        long inicio = System.nanoTime();
        try {
            var respuesta = cliente.generarRespuesta(instruccion);
            Files.writeString(carpeta.resolve("respuesta-reducido-3.txt"), respuesta.contenido(), StandardCharsets.UTF_8);
            var referencias = new ArrayList<Cita>();
            for (var pasaje : json.readTree(carpeta.resolve("contexto-seleccionado.json").toFile())) {
                referencias.add(new Cita(pasaje.path("id").asText(), null, null, null, null,
                        null, null, null, null, 0, null));
            }
            var validacion = new ValidadorRespuestaDocumental().validar(respuesta.contenido().trim(), referencias);
            var detalle = new LinkedHashMap<String, Object>();
            detalle.put("tipo_comprobacion", "Formato y referencias del validador original; no evalúa respaldo semántico");
            detalle.put("verificable_segun_codigo", validacion.verificable());
            detalle.put("texto_aceptado", validacion.respuesta());
            detalle.put("referencias_aceptadas", validacion.citas().stream().map(Cita::id).toList());
            detalle.put("abstencion_literal", respuesta.contenido().trim().equals("No hay información suficiente en los documentos proporcionados."));
            json.writerWithDefaultPrettyPrinter().writeValue(carpeta.resolve("validacion.json").toFile(), detalle);
            ejecucion.put("completada", true);
            ejecucion.put("segundos_generacion", (System.nanoTime() - inicio) / 1_000_000_000.0);
            json.writerWithDefaultPrettyPrinter().writeValue(carpeta.resolve("ejecucion.json").toFile(), ejecucion);
            System.out.println(json.writeValueAsString(ejecucion));
            System.out.println(respuesta.contenido());
        } catch (Exception error) {
            ejecucion.put("completada", false);
            ejecucion.put("tipo_error", error.getClass().getSimpleName());
            ejecucion.put("mensaje", String.valueOf(error.getMessage()).replace(clave, "[OCULTA]"));
            json.writerWithDefaultPrettyPrinter().writeValue(carpeta.resolve("ejecucion.json").toFile(), ejecucion);
            throw new IllegalStateException("La generación no se completó; consultar ejecucion.json");
        }
    }
}
