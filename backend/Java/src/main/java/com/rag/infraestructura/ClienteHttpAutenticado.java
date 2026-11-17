package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.error.ExcepcionServicioExterno;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;

public class ClienteHttpAutenticado {
    private static final MediaType JSON = MediaType.get("application/json");

    private final OkHttpClient cliente;
    private final ObjectMapper conversorJson;

    public ClienteHttpAutenticado(OkHttpClient cliente, ObjectMapper conversorJson) {
        this.cliente = cliente.newBuilder()
                .followRedirects(false)
                .retryOnConnectionFailure(false)
                .build();
        this.conversorJson = conversorJson;
    }

    public JsonNode enviarPostJson(String servicio, String url, Headers cabeceras, Object solicitud) {
        try {
            Request peticion = new Request.Builder()
                    .url(url)
                    .headers(cabeceras)
                    .post(RequestBody.create(conversorJson.writeValueAsString(solicitud), JSON))
                    .build();
            try (Response respuesta = cliente.newCall(peticion).execute()) {
                if (!respuesta.isSuccessful()) {
                    throw new ExcepcionServicioExterno(
                            servicio, servicio + " respondió con estado HTTP " + respuesta.code(), respuesta.code());
                }
                ResponseBody cuerpo = respuesta.body();
                return cuerpo == null ? null : conversorJson.readTree(cuerpo.byteStream());
            }
        } catch (IOException excepcion) {
            // Las excepciones del transporte o del parser pueden contener contenido de la API.
            throw new ExcepcionServicioExterno(servicio, "No se pudo completar la solicitud a " + servicio);
        }
    }
}
