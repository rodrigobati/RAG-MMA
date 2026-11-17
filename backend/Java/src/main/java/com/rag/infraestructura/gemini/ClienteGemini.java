package com.rag.infraestructura.gemini;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.infraestructura.ClienteHttpAutenticado;
import okhttp3.Headers;
import okhttp3.OkHttpClient;

import java.util.ArrayList;
import java.util.List;

public class ClienteGemini implements ModeloLenguaje {
    private static final String SERVICIO = "Gemini";
    private static final String URL_INTERACTIONS = "https://generativelanguage.googleapis.com/v1beta/interactions";
    private static final String REVISION = "2026-05-20";

    private final ClienteHttpAutenticado cliente;
    private final String modelo;
    private final Headers cabeceras;

    public ClienteGemini(
            OkHttpClient cliente,
            ObjectMapper conversorJson,
            String modelo,
            String clave) {
        String claveLimpia = clave.strip();
        if (claveLimpia.isEmpty()) {
            throw new IllegalArgumentException("Falta GEMINI_API_KEY para el proveedor Gemini");
        }
        if (!claveLimpia.matches("[!-~]+")) {
            throw new IllegalArgumentException("GEMINI_API_KEY contiene caracteres inválidos");
        }
        if (modelo.isBlank()) {
            throw new IllegalArgumentException("Falta GEMINI_MODEL para el proveedor Gemini");
        }
        this.cliente = new ClienteHttpAutenticado(cliente, conversorJson);
        this.modelo = modelo.strip();
        this.cabeceras = Headers.of("x-goog-api-key", claveLimpia, "Api-Revision", REVISION);
    }

    @Override
    public RespuestaGenerada generarRespuesta(String instruccion) {
        SolicitudGemini solicitud = new SolicitudGemini(
                modelo, instruccion, false, new ConfiguracionGeneracionGemini("low"));
        return interpretarRespuesta(cliente.enviarPostJson(SERVICIO, URL_INTERACTIONS, cabeceras, solicitud));
    }

    private RespuestaGenerada interpretarRespuesta(JsonNode respuesta) {
        if (respuesta == null || !"completed".equals(respuesta.path("status").asText())) {
            throw new ExcepcionServicioExterno(SERVICIO, "Gemini no completó la respuesta");
        }

        List<String> partes = new ArrayList<>();
        for (JsonNode paso : respuesta.path("steps")) {
            if (!"model_output".equals(paso.path("type").asText())) {
                continue;
            }
            for (JsonNode contenido : paso.path("content")) {
                if ("text".equals(contenido.path("type").asText()) && contenido.path("text").isTextual()) {
                    partes.add(contenido.path("text").asText());
                }
            }
        }
        if (partes.isEmpty()) {
            throw new ExcepcionServicioExterno(SERVICIO, "Gemini no devolvió contenido de texto");
        }
        return new RespuestaGenerada(String.join("", partes));
    }

    private record SolicitudGemini(
            String model,
            String input,
            boolean store,
            ConfiguracionGeneracionGemini generation_config) {
    }

    private record ConfiguracionGeneracionGemini(String thinking_level) {
    }
}
