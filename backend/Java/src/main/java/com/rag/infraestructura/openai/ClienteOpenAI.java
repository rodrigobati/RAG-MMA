package com.rag.infraestructura.openai;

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

public class ClienteOpenAI implements ModeloLenguaje {
    private static final String SERVICIO = "OpenAI";
    private static final String URL_RESPONSES = "https://api.openai.com/v1/responses";

    private final ClienteHttpAutenticado cliente;
    private final String modelo;
    private final Headers cabeceras;

    public ClienteOpenAI(
            OkHttpClient cliente,
            ObjectMapper conversorJson,
            String modelo,
            String clave) {
        String claveLimpia = clave.strip();
        if (claveLimpia.isEmpty()) {
            throw new IllegalArgumentException("Falta OPENAI_API_KEY para el proveedor OpenAI");
        }
        if (!claveLimpia.matches("[!-~]+")) {
            throw new IllegalArgumentException("OPENAI_API_KEY contiene caracteres inválidos");
        }
        if (modelo.isBlank()) {
            throw new IllegalArgumentException("Falta OPENAI_MODEL para el proveedor OpenAI");
        }
        this.cliente = new ClienteHttpAutenticado(cliente, conversorJson);
        this.modelo = modelo.strip();
        this.cabeceras = Headers.of("Authorization", "Bearer " + claveLimpia);
    }

    @Override
    public RespuestaGenerada generarRespuesta(String instruccion) {
        SolicitudOpenAI solicitud = new SolicitudOpenAI(modelo, instruccion, false);
        return interpretarRespuesta(cliente.enviarPostJson(SERVICIO, URL_RESPONSES, cabeceras, solicitud));
    }

    private RespuestaGenerada interpretarRespuesta(JsonNode respuesta) {
        if (respuesta == null || !"completed".equals(respuesta.path("status").asText())) {
            throw new ExcepcionServicioExterno(SERVICIO, "OpenAI no completó la respuesta");
        }

        List<String> partes = new ArrayList<>();
        for (JsonNode elemento : respuesta.path("output")) {
            if (!"message".equals(elemento.path("type").asText())
                    || "commentary".equals(elemento.path("phase").asText())) {
                continue;
            }
            for (JsonNode contenido : elemento.path("content")) {
                String tipo = contenido.path("type").asText();
                if ("refusal".equals(tipo)) {
                    throw new ExcepcionServicioExterno(SERVICIO, "OpenAI rechazó generar una respuesta");
                }
                if ("output_text".equals(tipo) && contenido.path("text").isTextual()) {
                    partes.add(contenido.path("text").asText());
                }
            }
        }
        if (partes.isEmpty()) {
            throw new ExcepcionServicioExterno(SERVICIO, "OpenAI no devolvió contenido de texto");
        }
        return new RespuestaGenerada(String.join("", partes));
    }

    private record SolicitudOpenAI(String model, String input, boolean store) {
    }
}
