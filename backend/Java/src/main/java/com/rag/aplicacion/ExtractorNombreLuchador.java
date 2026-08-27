package com.rag.aplicacion;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ExtractorNombreLuchador {

    private static final String PARTE_NOMBRE = "[\\p{Lu}][\\p{L}'’.-]*";
    private static final String NOMBRE_COMPLETO = "(" + PARTE_NOMBRE
            + "(?:\\s+" + PARTE_NOMBRE + "){1,4}"
            + "(?:\\s*\\([\\p{Lu}. ]+\\))?)";

    private static final Pattern CAMPO_NOMBRE = Pattern.compile(
            "(?m)^\\s*(?i:nombre|luchador|peleador)\\s*:?\\s*"
                    + NOMBRE_COMPLETO
                    + "(?=\\s*(?:[.,;|]|$))");

    private static final Pattern TITULO_PERFIL = Pattern.compile(
            "(?m)^\\s*" + NOMBRE_COMPLETO
                    + "\\s*[–—-]\\s*(?i:perfil)\\b");

    public Optional<String> nombreExplicito(String texto) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }

        Optional<String> nombreEnCampo = primeraCoincidencia(CAMPO_NOMBRE, texto);
        return nombreEnCampo.isPresent()
                ? nombreEnCampo
                : primeraCoincidencia(TITULO_PERFIL, texto);
    }

    public String nombreAlternativo(String texto, String idDocumento) {
        return nombreExplicito(texto).orElseGet(() -> formatearIdentificador(idDocumento));
    }

    private Optional<String> primeraCoincidencia(Pattern patron, String texto) {
        Matcher coincidencia = patron.matcher(texto);
        return coincidencia.find()
                ? Optional.of(coincidencia.group(1).replaceAll("\\s+", " ").trim())
                : Optional.empty();
    }

    private String formatearIdentificador(String idDocumento) {
        if (idDocumento == null || idDocumento.isBlank()) {
            return "Luchador sin identificar";
        }

        String[] palabras = idDocumento
                .replace('-', ' ')
                .replaceAll("(?i)\\b(?:profile|perfil)\\b", "")
                .trim()
                .split("\\s+");

        StringBuilder resultado = new StringBuilder();
        for (String palabra : palabras) {
            if (!palabra.isEmpty()) {
                resultado.append(Character.toUpperCase(palabra.charAt(0)))
                        .append(palabra.substring(1).toLowerCase())
                        .append(' ');
            }
        }
        return resultado.toString().trim();
    }
}
