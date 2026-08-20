package com.rag.aplicacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.Cita;
import com.rag.dto.RespuestaConsulta;
import com.rag.infraestructura.ClienteQdrant;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ServicioConsultaDocumental {
    private static final String RESPUESTA_INSUFICIENTE =
            "No hay información suficiente en los documentos proporcionados.";
    private static final Pattern REFERENCIA_CITA =
            Pattern.compile("\\[(C\\d+)]", Pattern.CASE_INSENSITIVE);

    private final GeneradorVectores generadorVectores;
    private final ClienteQdrant clienteQdrant;
    private final ModeloLenguaje modeloLenguaje;

    public ServicioConsultaDocumental(
            GeneradorVectores generadorVectores,
            ClienteQdrant clienteQdrant,
            ModeloLenguaje modeloLenguaje) {
        this.generadorVectores = generadorVectores;
        this.clienteQdrant = clienteQdrant;
        this.modeloLenguaje = modeloLenguaje;
    }

    public RespuestaConsulta consultar(String pregunta, int k) throws Exception {
        return consultar(pregunta, k, List.of());
    }

    public RespuestaConsulta consultar(
            String pregunta,
            int k,
            List<String> idsDocumentosPermitidos) throws Exception {
        System.out.println("\n=== TRAZABILIDAD RAG ===");
        System.out.println("PREGUNTA: " + pregunta);
        System.out.println("K solicitado: " + k);

        float[] vectorConsulta = generadorVectores.generarVector(pregunta);
        System.out.println(
                "Vector generado: "
                        + vectorConsulta.length
                        + " dimensiones");
        System.out.println(
                "Primeros 5 valores: ["
                        + vectorConsulta[0] + ", "
                        + vectorConsulta[1] + ", "
                        + vectorConsulta[2] + ", "
                        + vectorConsulta[3] + ", "
                        + vectorConsulta[4] + "]");

        JsonNode resultadoBusqueda = clienteQdrant.buscar(
                vectorConsulta,
                k,
                idsDocumentosPermitidos);
        JsonNode puntos = resultadoBusqueda.get("result");
        System.out.println(
                "\nFRAGMENTOS RECUPERADOS: " + puntos.size());

        StringBuilder contexto = new StringBuilder();
        List<Cita> citas = new ArrayList<>();
        int utilizados = 0;

        for (JsonNode punto : puntos) {
            JsonNode cargaUtil = punto.path("payload");
            String texto = cargaUtil.path("text").asText("");
            String idDocumento = cargaUtil.path("doc_id").asText("");
            int pagina = cargaUtil.path("page").asInt(0);
            int indiceFragmento =
                    cargaUtil.path("chunk_index").asInt(0);
            Integer caracterInicio =
                    enteroONulo(cargaUtil, "char_start");
            Integer caracterFin =
                    enteroONulo(cargaUtil, "char_end");
            String nombreFuente =
                    cargaUtil.path("source_name").asText("");
            if (nombreFuente.isBlank()) {
                nombreFuente = idDocumento;
            }
            double puntuacion =
                    punto.path("score").asDouble(0.0);
            String idPunto = punto.path("id").asText("");

            System.out.println(
                    "\n--- Fragmento #" + (utilizados + 1) + " ---");
            System.out.println("Puntuación: " + puntuacion);
            System.out.println(
                    "ID documento: " + idDocumento
                            + " | Página: " + pagina
                            + " | Fragmento: " + indiceFragmento);
            System.out.println(
                    "Texto (primeros 200 caracteres): "
                            + (texto.length() > 200
                                    ? texto.substring(0, 200) + "..."
                                    : texto));

            if (texto.isBlank()) {
                System.out.println("Fragmento vacío, omitido");
                continue;
            }

            String idCita = "C" + (utilizados + 1);
            String localizador =
                    idDocumento
                            + ":p"
                            + pagina
                            + ":f"
                            + indiceFragmento;
            Cita cita = new Cita(
                    idCita,
                    localizador,
                    idPunto,
                    idDocumento,
                    nombreFuente,
                    pagina,
                    indiceFragmento,
                    caracterInicio,
                    caracterFin,
                    puntuacion,
                    texto);

            contexto.append("[")
                    .append(idCita)
                    .append("] Documento: ")
                    .append(nombreFuente)
                    .append(" | ID documento: ")
                    .append(idDocumento)
                    .append(" | Página: ")
                    .append(pagina)
                    .append(" | Fragmento: ")
                    .append(indiceFragmento)
                    .append("\n")
                    .append(texto)
                    .append("\n---\n");
            citas.add(cita);
            if (++utilizados >= k) {
                break;
            }
        }

        System.out.println(
                "\nFRAGMENTOS ÚTILES: "
                        + utilizados
                        + "/"
                        + puntos.size());
        String instruccion = """
                Eres un asistente de análisis técnico. REGLAS ESTRICTAS:

                1. Basá tu respuesta EXCLUSIVAMENTE en la información del CONTEXTO proporcionado.
                2. NO uses conocimiento externo, datos históricos reales ni información que no esté en el CONTEXTO.
                3. NO inventes enfrentamientos, resultados o datos que no estén explícitamente mencionados.
                4. Cada afirmación factual debe terminar con una o más referencias como [C1] o [C1][C3].
                5. Usa EXCLUSIVAMENTE los identificadores [C#] presentes en el CONTEXTO; nunca inventes una referencia.
                6. Coloca la referencia inmediatamente después de la afirmación que respalda.
                7. Si una afirmación combina varias fuentes, incluye todas las referencias correspondientes.
                8. Si el CONTEXTO no contiene información suficiente, responde exactamente:
                   "No hay información suficiente en los documentos proporcionados." y no agregues citas.
                9. Responde en español de forma clara y precisa.

                Pregunta: %s

                CONTEXTO:
                %s

                Respuesta basada únicamente en el contexto anterior:
                """.formatted(pregunta, contexto.toString());

        System.out.println("\n=== INSTRUCCIÓN ENVIADA AL LLM ===");
        System.out.println(
                "Longitud total: "
                        + instruccion.length()
                        + " caracteres");
        System.out.println(
                "Longitud del contexto: "
                        + contexto.length()
                        + " caracteres");
        System.out.println("\nInstrucción completa:");
        System.out.println(
                instruccion.length() > 1500
                        ? instruccion.substring(0, 1500)
                                + "\n... [truncada]"
                        : instruccion);

        String respuesta = modeloLenguaje
                .generarRespuesta(instruccion)
                .contenido()
                .trim();
        if (esRespuestaInsuficiente(respuesta)) {
            respuesta = RESPUESTA_INSUFICIENTE;
        }

        List<Cita> citasSeleccionadas =
                seleccionarCitas(respuesta, citas);
        if (citasSeleccionadas.isEmpty()
                && !citas.isEmpty()
                && !esRespuestaInsuficiente(respuesta)) {
            String idsRecuperados = citas.stream()
                    .map(Cita::id)
                    .map(id -> "[" + id + "]")
                    .reduce(
                            (izquierdo, derecho) ->
                                    izquierdo + " " + derecho)
                    .orElse("");
            respuesta +=
                    "\n\nFuentes recuperadas "
                            + "(sin referencias explícitas del modelo): "
                            + idsRecuperados;
            citasSeleccionadas = List.copyOf(citas);
        }

        System.out.println("\n=== RESPUESTA DEL LLM ===");
        System.out.println(respuesta);
        System.out.println(
                "\nCitas recuperadas: "
                        + citas.size()
                        + " | Citas referenciadas: "
                        + citasSeleccionadas.size());
        System.out.println("=== FIN DE TRAZABILIDAD ===\n");

        return new RespuestaConsulta(respuesta, citasSeleccionadas);
    }

    private Integer enteroONulo(JsonNode nodo, String campo) {
        JsonNode valor = nodo.get(campo);
        return valor == null
                        || valor.isNull()
                        || !valor.canConvertToInt()
                ? null
                : valor.asInt();
    }

    private List<Cita> seleccionarCitas(
            String respuesta,
            List<Cita> candidatas) {
        if (respuesta == null
                || respuesta.isBlank()
                || candidatas.isEmpty()
                || esRespuestaInsuficiente(respuesta)) {
            return List.of();
        }

        Map<String, Cita> porId = new LinkedHashMap<>();
        for (Cita cita : candidatas) {
            porId.put(cita.id().toUpperCase(Locale.ROOT), cita);
        }

        LinkedHashSet<Cita> seleccionadas = new LinkedHashSet<>();
        Matcher coincidencia = REFERENCIA_CITA.matcher(respuesta);
        while (coincidencia.find()) {
            Cita cita = porId.get(
                    coincidencia.group(1).toUpperCase(Locale.ROOT));
            if (cita != null) {
                seleccionadas.add(cita);
            } else {
                System.err.println(
                        "Referencia desconocida generada por el modelo: ["
                                + coincidencia.group(1)
                                + "]");
            }
        }
        return List.copyOf(seleccionadas);
    }

    private boolean esRespuestaInsuficiente(String respuesta) {
        if (respuesta == null) {
            return false;
        }

        String normalizada = Normalizer.normalize(
                        respuesta,
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        boolean declaraAusencia =
                normalizada.contains("no hay informacion")
                        || normalizada.contains("no hay mencion")
                        || normalizada.contains("no se menciona")
                        || normalizada.contains(
                                "los documentos no contienen informacion");
        return declaraAusencia && normalizada.contains("document");
    }
}