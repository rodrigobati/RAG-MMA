package com.rag.aplicacion;

import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.ResultadoValidacionDocumental;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.Cita;
import com.rag.dto.RespuestaConsulta;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ServicioConsultaDocumental {
    private static final String RESPUESTA_INSUFICIENTE =
            "No hay información suficiente en los documentos proporcionados.";
    private static final int LONGITUD_MAXIMA_PASAJE = 500;

    private final GeneradorVectores generadorVectores;
    private final AlmacenDocumental almacenDocumental;
    private final ModeloLenguaje modeloLenguaje;
    private final ValidadorRespuestaDocumental validadorRespuesta;

    public ServicioConsultaDocumental(
            GeneradorVectores generadorVectores,
            AlmacenDocumental almacenDocumental,
            ModeloLenguaje modeloLenguaje,
            ValidadorRespuestaDocumental validadorRespuesta) {
        this.generadorVectores = generadorVectores;
        this.almacenDocumental = almacenDocumental;
        this.modeloLenguaje = modeloLenguaje;
        this.validadorRespuesta = validadorRespuesta;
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

        List<FragmentoRecuperado> fragmentosRecuperados =
                almacenDocumental.buscar(
                vectorConsulta,
                k,
                idsDocumentosPermitidos);
        System.out.println(
                "\nFRAGMENTOS RECUPERADOS: "
                        + fragmentosRecuperados.size());

        StringBuilder contexto = new StringBuilder();
        List<Cita> citas = new ArrayList<>();
        int utilizados = 0;

        for (FragmentoRecuperado fragmento : fragmentosRecuperados) {
            String texto = fragmento.texto() == null ? "" : fragmento.texto();
            String idDocumento = fragmento.idDocumento();
            int pagina = fragmento.pagina();
            int indiceFragmento = fragmento.indiceFragmento();
            Integer caracterInicio = fragmento.caracterInicio();
            Integer caracterFin = fragmento.caracterFin();
            String nombreFuente = fragmento.nombreFuente();
            if (nombreFuente.isBlank()) {
                nombreFuente = idDocumento;
            }
            double puntuacion = fragmento.puntuacion();
            String idPunto = fragmento.idPunto();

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
                        + fragmentosRecuperados.size());
        if (citas.isEmpty()) {
            return new RespuestaConsulta(RESPUESTA_INSUFICIENTE, List.of());
        }

        String instruccion = construirInstruccion(
                pregunta,
                contexto.toString(),
                false);

        mostrarInstruccion(instruccion, contexto.length());

        String respuesta = modeloLenguaje
                .generarRespuesta(instruccion)
                .contenido()
                .trim();

        if (respuesta.isBlank() || esRespuestaInsuficiente(respuesta)) {
            System.out.println(
                    "La primera generación no aprovechó el contexto; "
                            + "se solicita una revisión guiada");
            String instruccionRevision = construirInstruccion(
                    pregunta,
                    contexto.toString(),
                    true);
            respuesta = modeloLenguaje
                    .generarRespuesta(instruccionRevision)
                    .contenido()
                    .trim();
        }

        if (respuesta.isBlank() || esRespuestaInsuficiente(respuesta)) {
            return respuestaConPasajesRecuperados(citas);
        }

        ResultadoValidacionDocumental validacion =
                validadorRespuesta.validar(respuesta, citas);
        if (!validacion.verificable()) {
            System.err.println(
                    "La respuesta generada no contiene afirmaciones verificables; "
                            + "se devuelven los pasajes recuperados");
            return respuestaConPasajesRecuperados(citas);
        }

        System.out.println("\n=== RESPUESTA VERIFICADA ===");
        System.out.println(validacion.respuesta());
        System.out.println(
                "\nCitas recuperadas: "
                        + citas.size()
                        + " | Citas respaldadas: "
                        + validacion.citas().size());
        System.out.println("=== FIN DE TRAZABILIDAD ===\n");

        return new RespuestaConsulta(
                validacion.respuesta(),
                validacion.citas());
    }

    private String construirInstruccion(
            String pregunta,
            String contexto,
            boolean revisionGuiada) {
        String indicacionRevision = revisionGuiada
                ? """
                REVISIÓN GUIADA:
                - Ya se recuperaron pasajes relacionados con la pregunta. Revisalos uno por uno.
                - No declares ausencia de información sólo porque ningún pasaje responda todo por sí solo.
                - Para una pregunta amplia, enumerá por separado cada característica explícitamente respaldada.
                - Si al menos un pasaje permite responder una parte, respondé esa parte y no inventes el resto.
                """
                : "";

        return """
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
                10. Escribí una sola afirmación factual por línea y colocá sus citas en esa misma línea.
                11. No escribas introducciones, conclusiones ni encabezados que contengan datos sin citas.

                %s

                Pregunta: %s

                CONTEXTO:
                %s

                Respuesta basada únicamente en el contexto anterior:
                """.formatted(indicacionRevision, pregunta, contexto);
    }

    private void mostrarInstruccion(String instruccion, int longitudContexto) {
        System.out.println("\n=== INSTRUCCIÓN ENVIADA AL LLM ===");
        System.out.println(
                "Longitud total: "
                        + instruccion.length()
                        + " caracteres");
        System.out.println(
                "Longitud del contexto: "
                        + longitudContexto
                        + " caracteres");
        System.out.println("\nInstrucción completa:");
        System.out.println(
                instruccion.length() > 1500
                        ? instruccion.substring(0, 1500)
                                + "\n... [truncada]"
                        : instruccion);
    }

    private RespuestaConsulta respuestaConPasajesRecuperados(List<Cita> citas) {
        StringBuilder respuesta = new StringBuilder(
                "No se pudo generar una síntesis completamente respaldada. "
                        + "Estos son los pasajes recuperados más relacionados:\n");
        for (Cita cita : citas) {
            respuesta.append("\n- «")
                    .append(limitarPasaje(cita.texto()))
                    .append("» [")
                    .append(cita.id())
                    .append("]");
        }
        return new RespuestaConsulta(respuesta.toString(), citas);
    }

    private String limitarPasaje(String texto) {
        String normalizado = texto.replaceAll("\\s+", " ").trim();
        return normalizado.length() <= LONGITUD_MAXIMA_PASAJE
                ? normalizado
                : normalizado.substring(0, LONGITUD_MAXIMA_PASAJE) + "…";
    }

    private boolean esRespuestaInsuficiente(String respuesta) {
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
