package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ResultadoValidacionDocumental;
import com.rag.dto.Cita;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class ValidadorRespuestaDocumental {

    private static final Pattern REFERENCIA_CITA =
            Pattern.compile("\\[\\s*(C\\d+(?:\\s*,\\s*C\\d+)*)\\s*]", Pattern.CASE_INSENSITIVE);

    public ResultadoValidacionDocumental validar(
            String respuesta,
            List<Cita> citasDisponibles) {
        if (respuesta == null || respuesta.isBlank()
                || citasDisponibles == null || citasDisponibles.isEmpty()) {
            return ResultadoValidacionDocumental.noVerificable();
        }

        Map<String, Cita> citasPorId = indexarCitas(citasDisponibles);
        List<LineaValidada> lineas = new ArrayList<>();
        for (String linea : respuesta.split("\\R")) {
            LineaValidada lineaValidada = validarLinea(linea, citasPorId);
            if (lineaValidada != null) {
                lineas.add(lineaValidada);
            }
        }
        return construirResultado(lineas);
    }

    private Map<String, Cita> indexarCitas(List<Cita> citasDisponibles) {
        Map<String, Cita> citasPorId = new LinkedHashMap<>();
        for (Cita cita : citasDisponibles) {
            if (cita != null && cita.id() != null && !cita.id().isBlank()) {
                citasPorId.put(cita.id().trim().toUpperCase(Locale.ROOT), cita);
            }
        }
        return citasPorId;
    }

    private LineaValidada validarLinea(
            String linea,
            Map<String, Cita> citasPorId) {
        String texto = limpiarLinea(linea);
        if (texto.isBlank()) {
            return null;
        }

        Matcher referencias = REFERENCIA_CITA.matcher(texto);
        LinkedHashSet<Cita> citas = new LinkedHashSet<>();
        boolean encontroReferencia = false;
        while (referencias.find()) {
            encontroReferencia = true;
            for (String id : referencias.group(1).split("\\s*,\\s*")) {
                Cita cita = citasPorId.get(id.toUpperCase(Locale.ROOT));
                if (cita == null) {
                    return null;
                }
                citas.add(cita);
            }
        }
        if (!encontroReferencia || citas.isEmpty()) {
            return null;
        }

        String afirmacion = REFERENCIA_CITA.matcher(texto)
                .replaceAll("")
                .replaceAll("\\s+", " ")
                .replaceAll("\\s+([.,;:!?])", "$1")
                .trim();
        return afirmacion.isBlank()
                ? null
                : new LineaValidada(afirmacion, List.copyOf(citas));
    }

    private String limpiarLinea(String linea) {
        return linea.trim()
                .replaceFirst("^#{1,6}\\s*", "")
                .replaceFirst("^(?:[-*+]\\s+|\\d+[.)]\\s+)", "")
                .trim();
    }

    private ResultadoValidacionDocumental construirResultado(
            List<LineaValidada> lineas) {
        if (lineas.isEmpty()) {
            return ResultadoValidacionDocumental.noVerificable();
        }

        String respuesta = lineas.stream()
                .map(this::formatearLinea)
                .collect(Collectors.joining("\n"));
        LinkedHashSet<Cita> citas = new LinkedHashSet<>();
        lineas.forEach(linea -> citas.addAll(linea.citas()));
        return new ResultadoValidacionDocumental(
                respuesta,
                List.copyOf(citas),
                true);
    }

    private String formatearLinea(LineaValidada linea) {
        String referencias = linea.citas().stream()
                .map(cita -> "[" + cita.id() + "]")
                .collect(Collectors.joining());
        return "- " + linea.texto() + " " + referencias;
    }

    private record LineaValidada(String texto, List<Cita> citas) {
    }
}
