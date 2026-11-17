import com.rag.AplicacionRag;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.SpringApplication;

/** Registro diagnóstico: conserva la entrada y la salida sin modificar sus contenidos. */
public class RegistroRespuesta {
    public static void main(String[] args) {
        AtomicInteger secuencia = new AtomicInteger();
        Path destino = Path.of(System.getenv().getOrDefault("DIRECTORIO_CAPTURAS", "/capturas"));
        SpringApplication aplicacion = new SpringApplication(AplicacionRag.class);
        aplicacion.addInitializers(contexto -> contexto.getBeanFactory().addBeanPostProcessor(
                new BeanPostProcessor() {
                    @Override
                    public Object postProcessAfterInitialization(Object bean, String nombre) {
                        if (!(bean instanceof ModeloLenguaje original)) {
                            return bean;
                        }
                        return (ModeloLenguaje) instruccion -> {
                            String numero = String.format("%02d", secuencia.incrementAndGet());
                            Files.createDirectories(destino);
                            Files.writeString(destino.resolve(numero + "-instruccion.txt"),
                                    instruccion, StandardCharsets.UTF_8);
                            Files.writeString(destino.resolve(numero + "-inicio.txt"),
                                    Instant.now().toString(), StandardCharsets.UTF_8);
                            RespuestaGenerada respuesta = original.generarRespuesta(instruccion);
                            Files.writeString(destino.resolve(numero + "-respuesta.txt"),
                                    respuesta.contenido(), StandardCharsets.UTF_8);
                            return respuesta;
                        };
                    }
                }));
        aplicacion.run(args);
    }
}
