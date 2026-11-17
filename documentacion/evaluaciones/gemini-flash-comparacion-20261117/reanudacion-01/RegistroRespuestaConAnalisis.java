import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.rag.AplicacionRag;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okio.Buffer;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.SpringApplication;

/** Ejecuta el JAR original con thinking_level=low solo en el proceso temporal de diagnóstico. */
public class RegistroRespuestaConAnalisis {
    public static void main(String[] args) {
        AtomicInteger secuencia = new AtomicInteger();
        AtomicInteger secuenciaHttp = new AtomicInteger();
        Path destino = Path.of("/capturas");
        ObjectMapper json = new ObjectMapper();
        String clave = System.getenv("GEMINI_API_KEY").strip();
        SpringApplication aplicacion = new SpringApplication(AplicacionRag.class);
        aplicacion.addInitializers(contexto -> contexto.getBeanFactory().addBeanPostProcessor(
                new BeanPostProcessor() {
                    @Override
                    public Object postProcessAfterInitialization(Object bean, String nombre) {
                        if (bean instanceof OkHttpClient transporte) {
                            return transporte.newBuilder().addInterceptor(cadena -> {
                                var solicitud = cadena.request();
                                if (!solicitud.url().host().equals("generativelanguage.googleapis.com")
                                        || !solicitud.url().encodedPath().equals("/v1beta/interactions")) {
                                    return cadena.proceed(solicitud);
                                }
                                Buffer buffer = new Buffer();
                                solicitud.body().writeTo(buffer);
                                ObjectNode objeto = (ObjectNode) json.readTree(buffer.readByteArray());
                                objeto.putObject("generation_config").put("thinking_level", "low");
                                byte[] configurado = json.writeValueAsBytes(objeto);
                                if (new String(configurado, StandardCharsets.UTF_8).contains(clave)) {
                                    throw new java.io.IOException("No se registra una solicitud con credenciales.");
                                }
                                Files.createDirectories(destino);
                                String numero = String.format("%02d", secuenciaHttp.incrementAndGet());
                                Files.write(destino.resolve(numero + "-solicitud-http.json"), configurado);
                                return cadena.proceed(solicitud.newBuilder().post(RequestBody.create(
                                        configurado, MediaType.get("application/json; charset=utf-8"))).build());
                            }).build();
                        }
                        if (!(bean instanceof ModeloLenguaje original)) return bean;
                        return (ModeloLenguaje) instruccion -> {
                            String numero = String.format("%02d", secuencia.incrementAndGet());
                            Files.createDirectories(destino);
                            Files.writeString(destino.resolve(numero + "-instruccion.txt"), instruccion, StandardCharsets.UTF_8);
                            Files.writeString(destino.resolve(numero + "-inicio.txt"), Instant.now().toString(), StandardCharsets.UTF_8);
                            RespuestaGenerada respuesta = original.generarRespuesta(instruccion);
                            Files.writeString(destino.resolve(numero + "-respuesta.txt"), respuesta.contenido(), StandardCharsets.UTF_8);
                            return respuesta;
                        };
                    }
                }));
        aplicacion.run(args);
    }
}
