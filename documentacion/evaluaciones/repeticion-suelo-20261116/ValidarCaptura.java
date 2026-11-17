import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ValidadorRespuestaDocumental;
import com.rag.dto.Cita;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;

/** Reproduce la validación sin realizar llamadas al modelo ni a las bases. */
public class ValidarCaptura {
    public static void main(String[] args) throws Exception {
        Path carpeta = Path.of("/capturas");
        ObjectMapper json = new ObjectMapper();
        String respuesta = Files.readString(carpeta.resolve("02-respuesta.txt"), StandardCharsets.UTF_8).trim();
        String instruccion = Files.readString(carpeta.resolve("02-instruccion.txt"), StandardCharsets.UTF_8);
        var api = json.readTree(carpeta.resolve("respuesta-api.json").toFile());
        List<Cita> citas = json.convertValue(api.get("citas"), new TypeReference<List<Cita>>() {});
        var resultado = new ValidadorRespuestaDocumental().validar(respuesta, citas);
        var salida = new LinkedHashMap<String, Object>();
        salida.put("respuesta_original", respuesta);
        salida.put("coincide_con_abstencion_permitida", respuesta.equals(
                "No hay información suficiente en los documentos proporcionados.") && instruccion.contains(respuesta));
        salida.put("citas_disponibles", citas.size());
        salida.put("verificable_segun_validador", resultado.verificable());
        salida.put("texto_devuelto_por_validador", resultado.respuesta());
        salida.put("citas_devueltas_por_validador", resultado.citas().size());
        System.out.println(json.writerWithDefaultPrettyPrinter().writeValueAsString(salida));
    }
}
