package com.rag.infraestructura;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.error.ExcepcionServicioExterno;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;

public class ClienteHttp {
    private final OkHttpClient cliente;
    private final ObjectMapper conversorJson;

    public ClienteHttp(
            OkHttpClient cliente,
            ObjectMapper conversorJson) {
        this.cliente = cliente;
        this.conversorJson = conversorJson;
    }

    public <T> T enviarPostJson(
            String url,
            Object cuerpo,
            Class<T> tipoRespuesta) throws Exception {
        return enviarJson(url, cuerpo, tipoRespuesta, "POST");
    }

    public <T> T enviarPutJson(
            String url,
            Object cuerpo,
            Class<T> tipoRespuesta) throws Exception {
        return enviarJson(url, cuerpo, tipoRespuesta, "PUT");
    }

    public <T> T obtenerJson(
            String url,
            Class<T> tipoRespuesta) throws Exception {
        return enviarJson(url, null, tipoRespuesta, "GET");
    }

    public String enviarPost(String url, Object cuerpo)
            throws Exception {
        return enviarJsonComoTexto(url, cuerpo, "POST");
    }

    private String enviarJsonComoTexto(
            String url,
            Object cuerpo,
            String metodo) throws Exception {
        String json = cuerpo == null
                ? ""
                : conversorJson.writeValueAsString(cuerpo);
        registrarSolicitud(url, metodo, json);

        Request solicitud = construirSolicitud(url, metodo, json);
        try (Response respuesta =
                cliente.newCall(solicitud).execute()) {
            String cuerpoRespuesta = respuesta.body() != null
                    ? respuesta.body().string()
                    : "";
            verificarRespuesta(url, respuesta, cuerpoRespuesta);
            System.out.println(
                    "[HTTP] "
                            + respuesta.code()
                            + " correcto (respuesta: "
                            + cuerpoRespuesta.length()
                            + " caracteres)");
            return cuerpoRespuesta;
        } catch (ExcepcionServicioExterno excepcion) {
            throw excepcion;
        } catch (IOException excepcion) {
            String servicio = nombreServicio(url);
            throw new ExcepcionServicioExterno(
                    servicio,
                    "No se pudo contactar con " + servicio,
                    excepcion);
        }
    }

    private <T> T enviarJson(
            String url,
            Object cuerpo,
            Class<T> tipoRespuesta,
            String metodo) throws Exception {
        String json = conversorJson.writeValueAsString(cuerpo);
        registrarSolicitud(url, metodo, json);

        Request solicitud = construirSolicitud(url, metodo, json);
        try (Response respuesta =
                cliente.newCall(solicitud).execute()) {
            String cuerpoRespuesta = respuesta.body() != null
                    ? respuesta.body().string()
                    : "";
            verificarRespuesta(url, respuesta, cuerpoRespuesta);
            System.out.println(
                    "[HTTP] "
                            + respuesta.code()
                            + " correcto (respuesta: "
                            + cuerpoRespuesta.length()
                            + " caracteres)");
            return conversorJson.readValue(
                    cuerpoRespuesta,
                    tipoRespuesta);
        } catch (ExcepcionServicioExterno excepcion) {
            throw excepcion;
        } catch (IOException excepcion) {
            String servicio = nombreServicio(url);
            throw new ExcepcionServicioExterno(
                    servicio,
                    "No se pudo procesar la respuesta de " + servicio,
                    excepcion);
        }
    }

    private Request construirSolicitud(
            String url,
            String metodo,
            String json) {
        RequestBody cuerpoSolicitud = RequestBody.create(
                json,
                MediaType.parse("application/json"));
        Request.Builder constructor =
                new Request.Builder().url(url);
        if ("POST".equals(metodo)) {
            constructor.post(cuerpoSolicitud);
        } else if ("PUT".equals(metodo)) {
            constructor.put(cuerpoSolicitud);
        } else {
            constructor.get();
        }
        return constructor.build();
    }

    private void verificarRespuesta(
            String url,
            Response respuesta,
            String cuerpoRespuesta) {
        if (respuesta.isSuccessful()) {
            return;
        }

        System.out.println(
                "[HTTP] ERROR "
                        + respuesta.code()
                        + " "
                        + respuesta.message());
        System.out.println(
                "[HTTP] Respuesta: "
                        + (cuerpoRespuesta.length() > 500
                                ? cuerpoRespuesta.substring(0, 500) + "..."
                                : cuerpoRespuesta));
        String servicio = nombreServicio(url);
        throw new ExcepcionServicioExterno(
                servicio,
                servicio
                        + " respondió con estado HTTP "
                        + respuesta.code(),
                respuesta.code());
    }

    private void registrarSolicitud(
            String url,
            String metodo,
            String json) {
        System.out.println("[HTTP] " + metodo + " " + url);
        if (!json.isEmpty()) {
            System.out.println(
                    "[HTTP] Tamaño del cuerpo: "
                            + json.length()
                            + " caracteres");
        }
    }

    private String nombreServicio(String url) {
        if (url.contains("qdrant") || url.contains("6333")) {
            return "Qdrant";
        }
        if (url.contains("generar-vectores")
                || url.contains("9000")) {
            return "el servicio de vectores semánticos";
        }
        if (url.contains("ollama") || url.contains("11434")) {
            return "Ollama";
        }
        return "el servicio externo";
    }
}
