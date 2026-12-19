package com.rag.infraestructura.codex;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.infraestructura.ClienteHttpAutenticado;
import okhttp3.Headers;
import okhttp3.OkHttpClient;

import java.net.URI;
import java.util.Map;
import java.util.Set;

/** Conecta con el servicio local que ejecuta Codex con la sesión de ChatGPT. */
public class ClienteCodex implements ModeloLenguaje {
    private ClienteHttpAutenticado cliente;
    private String url;
    private Headers cabeceras;

    public ClienteCodex(OkHttpClient http, ObjectMapper conversor, String url, String token) {
        URI direccion = URI.create(url);
        if (!"http".equals(direccion.getScheme()) || direccion.getHost() == null || !Set.of(
                "localhost", "127.0.0.1", "host.docker.internal", "::1", "[::1]").contains(direccion.getHost())) {
            throw new IllegalArgumentException("Codex requiere la URL del servicio local");
        }
        String tokenLocal = token.strip();
        if (tokenLocal.isEmpty() || !tokenLocal.matches("[!-~]+")) {
            throw new IllegalArgumentException("Falta un RAG_CODEX_TOKEN local válido");
        }
        this.cliente = new ClienteHttpAutenticado(http, conversor);
        this.url = url;
        this.cabeceras = Headers.of("Authorization", "Bearer " + tokenLocal);
    }

    @Override
    public RespuestaGenerada generarRespuesta(String instruccion) {
        var respuesta = cliente.enviarPostJson("Codex", url, cabeceras, Map.of("instruccion", instruccion));
        if (respuesta == null || !respuesta.path("contenido").isTextual()) {
            throw new ExcepcionServicioExterno("Codex", "Codex no devolvió contenido de texto");
        }
        return new RespuestaGenerada(respuesta.path("contenido").asText());
    }
}
