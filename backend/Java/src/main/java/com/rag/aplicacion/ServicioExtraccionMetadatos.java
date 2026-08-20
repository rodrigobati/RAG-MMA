package com.rag.aplicacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dominio.Luchador;
import com.rag.dominio.CriterioPerfilLuchador;
import com.rag.repositorio.RepositorioLuchadores;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ServicioExtraccionMetadatos {

    private final ObjectMapper conversorJson;
    private final RepositorioLuchadores repositorioLuchadores;
    private final ModeloLenguaje modeloLenguaje;
    private final NormalizadorMetadatosLuchador normalizadorMetadatos;
    private final CriterioPerfilLuchador criterioPerfilLuchador;

    public void extraerYGuardarMetadatosLuchador(String idDocumento, String textoCompleto) {
        System.out.println("\n======================================");
        System.out.println("=== EXTRAYENDO METADATOS ESTRUCTURADOS ===");
        System.out.println("======================================");
        System.out.println("ID del documento: " + idDocumento);

        try {
            // Usar LLM para extraer información estructurada del texto
            String instruccion = construirInstruccionExtraccion(textoCompleto);
            String respuesta = modeloLenguaje
                    .generarRespuesta(instruccion)
                    .contenido()
                    .trim();

            System.out.println("Respuesta LLM extracción:");
            System.out.println(respuesta);

            // Interpretar la respuesta y crear la entidad Luchador
            Luchador luchador = interpretarDatosLuchador(idDocumento, respuesta, textoCompleto);
            if (!criterioPerfilLuchador.seCumplePara(luchador)) {
                System.err.println("No se guardará metadatos para '" + idDocumento
                        + "': la extracción no identificó un perfil de luchador MMA/UFC válido");
                return;
            }

            if (luchador != null) {
                // Verificar si ya existe
                repositorioLuchadores.buscarPorIdDocumento(idDocumento).ifPresentOrElse(
                        existente -> {
                            System.out.println("Actualizando luchador existente: " + idDocumento);
                            luchador.setId(existente.id());
                            repositorioLuchadores.guardar(luchador);
                        },
                        () -> {
                            System.out.println("Creando nuevo luchador: " + idDocumento);
                            repositorioLuchadores.guardar(luchador);
                        });

                System.out.println("✓ Metadatos guardados en PostgreSQL");
                System.out.println("  - Nombre: " + luchador.nombre());
                System.out.println("  - Nacionalidad: " + luchador.nacionalidad());
                System.out.println("  - Categoría: " + luchador.nombreCategoriaPeso());
                System.out.println("  - Estilo: " + luchador.descripcionEstilosPelea());
            }

            System.out.println("======================================\n");

        } catch (Exception excepcion) {
            System.err.println("⚠️ Error extrayendo metadatos: " + excepcion.getMessage());
            excepcion.printStackTrace();
            // No fallar la ingesta completa si falla la extracción
        }
    }

    private String construirInstruccionExtraccion(String texto) {
        // Limitar el texto para no saturar la instrucción
        String textoLimitado = texto.length() > 4000 ? texto.substring(0, 4000) + "..." : texto;

        return """
                Analiza el siguiente texto sobre un peleador de MMA/UFC y extrae información estructurada.

                REGLAS OBLIGATORIAS:
                - Usa exclusivamente datos escritos en el texto. No uses conocimiento externo ni completes por fama.
                - Si el texto no declara un dato de forma explícita, devuelve null.
                - nacionalidad debe ser un país. Si no hay nacionalidad explícita, puede usarse el país de nacimiento.
                  No confundas lugar de entrenamiento, residencia o formación con nacionalidad.
                - categoriaPeso debe ser una categoría UFC canónica en inglés: Strawweight, Flyweight,
                  Bantamweight, Featherweight, Lightweight, Welterweight, Middleweight,
                  Light Heavyweight o Heavyweight.
                - guardia solo puede ser Orthodox, Southpaw o Switch, y únicamente si está declarada.
                - altura, alcance, récord, desglose de victorias y posicionRanking solo pueden contener
                  números que aparezcan explícitamente asociados a esos campos en el texto.
                - poseeTitulo debe ser true o false solo si el texto declara explícitamente el estado actual;
                  de lo contrario debe ser null.
                - Ejemplo: "Nacido en Georgia y formado en España" implica nacionalidad="Georgia",
                  no "Georgia/España".


                Responde ÚNICAMENTE en formato JSON exacto (sin markdown, sin explicaciones):
                {
                    "nombre": "Nombre completo",
                    "apodo": "Apodo o null",
                    "fechaNacimiento": "YYYY-MM-DD o null",
                    "nacionalidad": "País",
                    "categoriaPeso": "Categoría (ej: Bantamweight, Featherweight)",
                    "guardia": "Orthodox/Southpaw o null",
                    "altura": altura_en_cm o null,
                    "alcance": alcance_en_cm o null,
                    "victoriasTotales": número o null,
                    "derrotasTotales": número o null,
                    "empatesTotales": número o null,
                    "victoriasKo": número o null,
                    "victoriasSumision": número o null,
                    "victoriasDecision": número o null,
                    "estiloPelea": "Grappler/Striker/Wrestler/All-around o null",
                    "debutUfc": "YYYY-MM-DD o null",
                    "posicionRanking": número o null,
                    "poseeTitulo": true/false/null,
                    "notas": "Características destacadas basadas en el texto o null"
                }

                Si un campo no está en el texto, usa null.

                Texto del perfil:
                %s
                """.formatted(textoLimitado);
    }

    private Luchador interpretarDatosLuchador(String idDocumento, String respuestaLlm, String textoCompleto) {
        try {
            // Limpiar Markdown si existe
            String respuestaLimpia = respuestaLlm.trim()
                    .replaceAll("```json\\s*", "")
                    .replaceAll("```\\s*", "")
                    .trim();

            JsonNode json = conversorJson.readTree(respuestaLimpia);

            Luchador.LuchadorBuilder constructor = Luchador.builder()
                    .idDocumento(idDocumento)
                    .nombre(obtenerTextoONulo(json, "nombre"))
                    .apodo(obtenerTextoONulo(json, "apodo"))
                    .nacionalidad(obtenerTextoONulo(json, "nacionalidad"))
                    .categoriaPeso(obtenerTextoONulo(json, "categoriaPeso"))
                    .guardia(obtenerTextoONulo(json, "guardia"))
                    .altura(obtenerEnteroONulo(json, "altura"))
                    .alcance(obtenerEnteroONulo(json, "alcance"))
                    .victoriasTotales(obtenerEnteroONulo(json, "victoriasTotales"))
                    .derrotasTotales(obtenerEnteroONulo(json, "derrotasTotales"))
                    .empatesTotales(obtenerEnteroONulo(json, "empatesTotales"))
                    .victoriasKo(obtenerEnteroONulo(json, "victoriasKo"))
                    .victoriasSumision(obtenerEnteroONulo(json, "victoriasSumision"))
                    .victoriasDecision(obtenerEnteroONulo(json, "victoriasDecision"))
                    .estiloPelea(obtenerTextoONulo(json, "estiloPelea"))
                    .fechaNacimiento(obtenerFechaONulo(json, "fechaNacimiento"))
                    .debutUfc(obtenerFechaONulo(json, "debutUfc"))
                    .posicionRanking(obtenerEnteroONulo(json, "posicionRanking"))
                    .poseeTitulo(obtenerBooleanoONulo(json, "poseeTitulo"))
                    .notas(obtenerTextoONulo(json, "notas"));


            Luchador luchador = constructor.build();

            // Validación mínima
            if (luchador.nombre() == null || luchador.nombre().trim().isEmpty()) {
                System.err.println("⚠️ No se pudo extraer el nombre del peleador, usando alternativo");
                // Intentar extraer nombre del texto con regex simple
                luchador.setNombre(extraerNombreAlternativo(textoCompleto, idDocumento));
            }

            return normalizadorMetadatos.normalizar(luchador, textoCompleto);

        } catch (Exception excepcion) {
            System.err.println("Error interpretando el JSON del luchador: " + excepcion.getMessage());
            // Crear luchador mínimo con nombre extraído del idDocumento
            Luchador alternativo = Luchador.builder()
                    .idDocumento(idDocumento)
                    .nombre(extraerNombreAlternativo(textoCompleto, idDocumento))
                    .build();
            return normalizadorMetadatos.normalizar(alternativo, textoCompleto);
        }
    }

    private String obtenerTextoONulo(JsonNode json, String campo) {
        if (json.has(campo) && !json.get(campo).isNull()) {
            String valor = json.get(campo).asText().trim();
            return valor.isBlank()
                    || valor.equalsIgnoreCase("null")
                    || valor.equalsIgnoreCase("unknown")
                    || valor.equalsIgnoreCase("n/a")
                            ? null
                            : valor;
        }
        return null;
    }

    private Integer obtenerEnteroONulo(JsonNode json, String campo) {
        if (!json.has(campo) || json.get(campo).isNull()) {
            return null;
        }
        JsonNode valor = json.get(campo);
        if (valor.isIntegralNumber()) {
            return valor.asInt();
        }
        if (valor.isTextual()) {
            Matcher coincidencia = Pattern.compile("^\\s*(-?\\d+)\\s*(?:cm)?\\s*$", Pattern.CASE_INSENSITIVE)
                    .matcher(valor.asText());
            if (coincidencia.matches()) {
                return Integer.valueOf(coincidencia.group(1));
            }
        }
        return null;
    }

    private LocalDate obtenerFechaONulo(JsonNode json, String campo) {
        String valor = obtenerTextoONulo(json, campo);
        if (valor == null) {
            return null;
        }
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException excepcion) {
            System.err.println("⚠️ No se pudo interpretar " + campo + ": " + valor);
            return null;
        }
    }

    private Boolean obtenerBooleanoONulo(JsonNode json, String campo) {
        if (!json.has(campo) || json.get(campo).isNull()) {
            return null;
        }
        JsonNode valor = json.get(campo);
        if (valor.isBoolean()) {
            return valor.asBoolean();
        }
        if (valor.isTextual() && (valor.asText().equalsIgnoreCase("true")
                || valor.asText().equalsIgnoreCase("false"))) {
            return Boolean.valueOf(valor.asText());
        }
        return null;
    }

    private String extraerNombreAlternativo(String texto, String idDocumento) {
        // Intentar encontrar patrón "Name:" o líneas con nombres propios
        Pattern patronNombre = Pattern
                .compile("(?i)(?:nombre|luchador|peleador)\\s*:?\\s*([A-Z][a-z]+\\s+[A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)");
        Matcher coincidencia = patronNombre.matcher(texto);
        if (coincidencia.find()) {
            return coincidencia.group(1).trim();
        }

        // Alternativa: usar idDocumento formateado con capitalización simple
        String[] palabras = idDocumento.replaceAll("-", " ")
                .replaceAll("profile", "")
                .trim()
                .split("\\s+");

        StringBuilder resultado = new StringBuilder();
        for (String palabra : palabras) {
            if (!palabra.isEmpty()) {
                resultado.append(Character.toUpperCase(palabra.charAt(0)))
                        .append(palabra.substring(1).toLowerCase())
                        .append(" ");
            }
        }

        return resultado.toString().trim();
    }
}
