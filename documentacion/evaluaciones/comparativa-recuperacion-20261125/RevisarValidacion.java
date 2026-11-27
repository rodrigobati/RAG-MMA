import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ValidadorRespuestaDocumental;
import com.rag.dto.Cita;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;

/** Comprueba el formato con el validador original; no evalúa respaldo semántico. */
public class RevisarValidacion {
    public static void main(String[] args) throws Exception {
        String original = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8).trim();
        List<Cita> referencias = args[1].isEmpty() ? List.of() : Arrays.stream(args[1].split(","))
                .map(id -> new Cita(id, null, null, null, null, null, null, null, null, 0, null))
                .toList();
        ValidadorRespuestaDocumental validador = new ValidadorRespuestaDocumental();
        var resultado = validador.validar(original, referencias);
        List<Object> lineas = new ArrayList<>();
        for (String linea : original.split("\\R")) {
            if (linea.isBlank()) continue;
            var evaluacion = new LinkedHashMap<String, Object>();
            evaluacion.put("texto", linea);
            evaluacion.put("aceptada_por_validacion", validador.validar(linea, referencias).verificable());
            lineas.add(evaluacion);
        }
        var salida = new LinkedHashMap<String, Object>();
        salida.put("tipo_comprobacion", "Referencias disponibles y formato; sin evaluación semántica");
        salida.put("abstencion_literal", original.equals("No hay información suficiente en los documentos proporcionados."));
        salida.put("cantidad_referencias_disponibles", referencias.size());
        salida.put("verificable_segun_codigo", resultado.verificable());
        salida.put("texto_aceptado", resultado.respuesta());
        salida.put("referencias_aceptadas", resultado.citas().stream().map(Cita::id).toList());
        salida.put("salida_validacion_coincide_con_api", args[2].equals(HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(resultado.respuesta().getBytes(StandardCharsets.UTF_8)))));
        salida.put("lineas", lineas);
        System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(salida));
    }
}
