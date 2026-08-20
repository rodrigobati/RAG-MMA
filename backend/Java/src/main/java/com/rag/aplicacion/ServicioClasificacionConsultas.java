package com.rag.aplicacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.ClasificacionConsulta;
import com.rag.aplicacion.modelo.TipoConsulta;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ServicioClasificacionConsultas {

    private final ModeloLenguaje modeloLenguaje;
    private final ObjectMapper conversorJson;

    public ClasificacionConsulta clasificar(String pregunta) {
        System.out.println("\n======================================");
        System.out.println("=== CLASIFICANDO CONSULTA ===");
        System.out.println("======================================");
        System.out.println("Pregunta: " + pregunta);

        try {
            String instruccion = construirInstruccionClasificacion(pregunta);
            String respuesta = modeloLenguaje
                    .generarRespuesta(instruccion)
                    .contenido()
                    .trim();

            System.out.println("Respuesta del LLM para clasificación:");
            System.out.println(respuesta);

            ClasificacionConsulta clasificacion = refinarClasificacion(
                    pregunta,
                    interpretarClasificacion(respuesta));

            System.out.println(
                    "Tipo determinado: " + clasificacion.tipo());
            System.out.println(
                    "Confianza: " + clasificacion.confianza());
            System.out.println("======================================\n");

            return clasificacion;
        } catch (Exception excepcion) {
            System.err.println(
                    "Error en clasificación; se usa SEMANTICA: "
                            + excepcion.getMessage());
            return ClasificacionConsulta.builder()
                    .tipo(TipoConsulta.SEMANTICA)
                    .razonamiento("Error en clasificación automática")
                    .confianza(0.5)
                    .build();
        }
    }

    private String construirInstruccionClasificacion(String pregunta) {
        return """
                Eres un clasificador de consultas para un RAG adaptativo sobre luchadores de MMA/UFC.

                Clasifica la pregunta en UNA de estas categorías:

                1. SEMANTICA: preguntas conceptuales, de análisis o comparación cualitativa que requieren
                   comprender el significado del texto. Ejemplos:
                   - "¿Cuál es el estilo de lucha de Merab?"
                   - "¿Qué diferencias hay entre el enfoque de Merab y Topuria?"
                   - "¿Cómo es la estrategia defensiva de X?"

                2. ESTRUCTURADA: preguntas con filtros exactos, fechas, números, comparaciones numéricas,
                   criterios booleanos, conteos, agregaciones o listados completos. Ejemplos:
                   - "¿Qué luchadores nacieron después de 1980?"
                   - "¿Cuántas victorias tiene X?"
                   - "¿Quiénes son de nacionalidad georgiana?"
                   - "¿Qué luchadores tienen más de 20 victorias?"
                   - "¿Cuántos luchadores hay?"
                   - "Listame todos los luchadores"

                3. ESTRUCTURADA_SEMANTICA: preguntas que combinan análisis conceptual con filtros
                   estructurados. Ejemplos:
                   - "¿Cuál es el mejor golpeador entre los luchadores con más de 15 victorias?"
                   - "Compara el estilo de los georgianos con el de los rusos"
                   - "Analiza las fortalezas de los luchadores de nacionalidad georgiana"
                   - "Compara los golpeadores de peso pluma con los de peso gallo"

                Si una pregunta analítica limita el conjunto por nacionalidad, categoría, récord, fecha,
                posición o título, clasifícala como ESTRUCTURADA_SEMANTICA.

                Pregunta por clasificar: "%s"

                Responde únicamente con este JSON, sin formato adicional:
                {"tipo": "SEMANTICA|ESTRUCTURADA|ESTRUCTURADA_SEMANTICA",
                 "razonamiento": "breve justificación",
                 "confianza": 0.95}
                """.formatted(pregunta);
    }

    private ClasificacionConsulta refinarClasificacion(
            String pregunta,
            ClasificacionConsulta clasificacion) {
        String preguntaNormalizada = normalizarTexto(pregunta);

        boolean poseeFiltroEstructurado = contieneAlguno(
                preguntaNormalizada,
                List.of(
                        "nacionalidad", "georgia", "georgiano", "georgiana",
                        "rusia", "ruso", "rusa", "estados unidos",
                        "estadounidense", "brasil", "brasileno", "brasilena",
                        "mexico", "mexicano", "mexicana", "irlanda",
                        "irlandes", "irlandesa", "espana", "espanol",
                        "espanola", "peso pluma", "peso gallo",
                        "peso ligero", "peso welter", "peso medio",
                        "peso semipesado", "peso pesado", "peso mosca",
                        "featherweight", "bantamweight", "lightweight",
                        "welterweight", "middleweight", "heavyweight",
                        "flyweight", "mas de", "menos de", "al menos",
                        "como maximo", "antes de", "despues de", "ranking",
                        "campeon", "titulo", "victoria", "victorias",
                        "derrota", "derrotas"))
                || preguntaNormalizada.matches(".*\\btop\\s+\\d+\\b.*");

        boolean poseeIntencionSemantica = contieneAlguno(
                preguntaNormalizada,
                List.of(
                        "analiza", "analisis", "compara", "comparacion",
                        "mejor", "fortaleza", "debilidad", "estrategia",
                        "tecnica", "tactica", "diferencia", "ventaja",
                        "enfrentamiento"));

        if (poseeFiltroEstructurado
                && poseeIntencionSemantica
                && clasificacion.tipo()
                        != TipoConsulta.ESTRUCTURADA_SEMANTICA) {
            System.out.println(
                    "Ajuste determinístico: análisis y filtro estructurado "
                            + "=> ESTRUCTURADA_SEMANTICA");
            return ClasificacionConsulta.builder()
                    .tipo(TipoConsulta.ESTRUCTURADA_SEMANTICA)
                    .razonamiento(
                            "La consulta combina análisis conceptual "
                                    + "con un subconjunto estructurado")
                    .confianza(Math.max(
                            clasificacion.confianza(),
                            0.95))
                    .build();
        }

        if (poseeFiltroEstructurado
                && !poseeIntencionSemantica
                && clasificacion.tipo() == TipoConsulta.SEMANTICA) {
            System.out.println(
                    "Ajuste determinístico: filtro estructurado "
                            + "=> ESTRUCTURADA");
            return ClasificacionConsulta.builder()
                    .tipo(TipoConsulta.ESTRUCTURADA)
                    .razonamiento(
                            "La consulta contiene filtros resolubles "
                                    + "con datos estructurados")
                    .confianza(Math.max(
                            clasificacion.confianza(),
                            0.90))
                    .build();
        }

        return clasificacion;
    }

    private boolean contieneAlguno(
            String texto,
            List<String> terminos) {
        return terminos.stream().anyMatch(texto::contains);
    }

    private String normalizarTexto(String texto) {
        return Normalizer.normalize(
                        texto == null ? "" : texto,
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private ClasificacionConsulta interpretarClasificacion(
            String respuestaLlm) {
        try {
            String cerco = String.valueOf((char) 96).repeat(3);
            String respuestaLimpia = respuestaLlm.trim()
                    .replace(cerco + "json", "")
                    .replace(cerco, "")
                    .trim();

            JsonNode json = conversorJson.readTree(respuestaLimpia);

            String tipoTexto = json.get("tipo").asText().toUpperCase();
            TipoConsulta tipo = TipoConsulta.valueOf(tipoTexto);
            String razonamiento = json.has("razonamiento")
                    ? json.get("razonamiento").asText()
                    : "";
            double confianza = json.has("confianza")
                    ? json.get("confianza").asDouble()
                    : 0.8;

            return ClasificacionConsulta.builder()
                    .tipo(tipo)
                    .razonamiento(razonamiento)
                    .confianza(confianza)
                    .build();
        } catch (Exception excepcion) {
            System.err.println(
                    "Error al interpretar la clasificación JSON: "
                            + excepcion.getMessage());

            String respuestaNormalizada = normalizarTexto(respuestaLlm);
            if (contieneAlguno(
                    respuestaNormalizada,
                    List.of(
                            "nacieron", "despues de", "antes de",
                            "mas de", "menos de", "cuantas", "cuantos"))) {
                return ClasificacionConsulta.builder()
                        .tipo(TipoConsulta.ESTRUCTURADA)
                        .razonamiento(
                                "Se detectaron palabras clave de filtro "
                                        + "temporal o numérico")
                        .confianza(0.7)
                        .build();
            }

            return ClasificacionConsulta.builder()
                    .tipo(TipoConsulta.SEMANTICA)
                    .razonamiento("Clasificación predeterminada")
                    .confianza(0.6)
                    .build();
        }
    }
}
