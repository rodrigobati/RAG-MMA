package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ConsultaCve;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Gramática acotada: identificadores, conteos y fechas ISO o años de CVE incorporadas. */
@Component
public class InterpreteConsultasCve {
    private Pattern identificador = Pattern.compile("\\bCVE-[0-9]{4}-[0-9]{4,}\\b", Pattern.CASE_INSENSITIVE);
    private String fecha = "([0-9]{4}-[0-9]{2}-[0-9]{2}|(?:19|20)[0-9]{2})(?![0-9-])";
    // Pregunta documental al cerrar una cláusula o con CVE/vulnerabilidad como sujeto.
    private Pattern preguntaSoftware = Pattern.compile(
            "\\b(?:a\\s+)?que\\s+software\\s+afectan?\\b"
                    + "(?=\\s*(?:$|[?.,;:!]|(?:(?:la|las|el|los|cada|esta|estas)\\s+)?"
                    + "(?:cve|vulnerabilidad(?:es)?)\\b))");

    public boolean solicitaDatos(String pregunta) {
        String texto = normalizar(pregunta);
        return texto.matches(".*\\b(cve|vulnerabilidad\\w*)\\b.*")
                && !texto.matches(".*\\b(que significa|que es|como se calcula)\\b.*")
                && texto.matches(".*\\b(fecha\\w*|public\\w*|modific\\w*|actualiz\\w*|cuantos|cuantas|cantidad|total|lista\\w*|muestra\\w*|todos|todas)\\b.*");
    }

    public boolean solicitaAnalisis(String pregunta) {
        String texto = normalizar(pregunta);
        return texto.matches(".*\\b(explica\\w*|describe\\w*|describ\\w*|analiza\\w*|analisis|mitiga\\w*|impacto|riesgo\\w*|causa\\w*)\\b.*")
                || (texto.contains("compara") && !texto.contains("fecha"))
                || preguntaSoftware.matcher(texto).find();
    }

    public ConsultaCve interpretar(String pregunta) {
        List<String> ids = identificadores(pregunta);
        String texto = normalizar(identificador.matcher(pregunta).replaceAll(""));
        boolean modificacion = texto.matches(".*\\b(modific\\w*|actualiz\\w*)\\b.*");
        boolean conteo = texto.matches(".*\\b(cuantos|cuantas|cantidad|total)\\b.*");
        boolean interpretada = solicitaDatos(pregunta);
        String textoFiltros = preguntaSoftware.matcher(texto).replaceAll("");
        // No ignorar filtros que esta gramática todavía no sabe resolver.
        if (textoFiltros.matches(".*\\b(cvss|severidad|puntuacion|critica\\w*|producto\\w*|afecta\\w*|estado|cwe)\\b.*")
                || (modificacion && texto.contains("public"))) {
            interpretada = false;
        }
        LocalDate desde = null;
        LocalDate hasta = null;
        long fechasMencionadas = Pattern.compile(fecha).matcher(texto).results().count();
        if (texto.matches(".*\\b(ayer|hoy|manana|semana|mes)\\b.*")
                || texto.matches(".*\\b(ultimas|primeras)\\s+[0-9]+\\b.*")
                || (texto.matches(".*\\b(public\\w*|modific\\w*|actualiz\\w*)\\s+(en|el)\\b.*")
                        && fechasMencionadas == 0)
                || (texto.matches(".*\\bo\\b.*") && fechasMencionadas > 1)) {
            interpretada = false;
        }
        var rango = Pattern.compile("\\bentre\\s+" + fecha + "\\s+y\\s+" + fecha).matcher(texto);
        if (rango.find()) {
            desde = inicio(rango.group(1));
            hasta = siguiente(rango.group(2));
            interpretada = interpretada && fechasMencionadas == 2;
        } else {
            var limites = Pattern.compile("\\b(despues de|antes de|desde|hasta|en|el)\\s+" + fecha).matcher(texto);
            int cantidad = 0;
            while (limites.find()) {
                cantidad++;
                String valor = limites.group(2);
                switch (limites.group(1)) {
                    case "despues de" -> desde = mayor(desde, siguiente(valor));
                    case "desde" -> desde = mayor(desde, inicio(valor));
                    case "antes de" -> hasta = menor(hasta, inicio(valor));
                    case "hasta" -> hasta = menor(hasta, siguiente(valor));
                    default -> {
                        desde = mayor(desde, inicio(valor));
                        hasta = menor(hasta, siguiente(valor));
                    }
                }
            }
            if (cantidad != fechasMencionadas || texto.contains("entre")) {
                interpretada = false;
            }
        }
        if (interpretada && desde != null && hasta != null && !desde.isBefore(hasta)) {
            throw new IllegalArgumentException("El intervalo de fechas está invertido o vacío");
        }
        if (texto.matches(".*\\b(antes|despues|desde|hasta|entre)\\b.*") && desde == null && hasta == null
                && ids.size() < 2) {
            interpretada = false;
        }
        boolean descendente = texto.matches(".*\\b(reciente\\w*|descendente|ultima\\w*)\\b.*");
        return new ConsultaCve(ids, modificacion, desde, hasta, conteo, interpretada, descendente);
    }

    public List<String> identificadores(String pregunta) {
        return identificador.matcher(pregunta).results()
                .map(resultado -> resultado.group().toUpperCase(Locale.ROOT)).distinct().toList();
    }

    private LocalDate inicio(String valor) {
        try {
            return valor.length() == 4 ? LocalDate.of(Integer.parseInt(valor), 1, 1) : LocalDate.parse(valor);
        } catch (DateTimeException excepcion) {
            throw new IllegalArgumentException("La fecha indicada no es válida: " + valor, excepcion);
        }
    }

    private LocalDate mayor(LocalDate anterior, LocalDate nueva) {
        return anterior == null || nueva.isAfter(anterior) ? nueva : anterior;
    }

    private LocalDate menor(LocalDate anterior, LocalDate nueva) {
        return anterior == null || nueva.isBefore(anterior) ? nueva : anterior;
    }

    private LocalDate siguiente(String valor) {
        LocalDate inicio = inicio(valor);
        return valor.length() == 4 ? inicio.plusYears(1) : inicio.plusDays(1);
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
