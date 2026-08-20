package com.rag.infraestructura.ollama;

import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ollama.dto.RespuestaOllama;
import com.rag.infraestructura.ollama.dto.SolicitudOllama;

public class ClienteOllama implements ModeloLenguaje {
    private final ClienteHttp clienteHttp;
    private final String url;
    private final String modelo;

    public ClienteOllama(
            ClienteHttp clienteHttp,
            String url,
            String modelo) {
        this.clienteHttp = clienteHttp;
        this.url = url;
        this.modelo = modelo;
    }

    @Override
    public RespuestaGenerada generarRespuesta(String instruccion)
            throws Exception {
        SolicitudOllama solicitud =
                new SolicitudOllama(modelo, instruccion, false);
        RespuestaOllama respuesta = clienteHttp.enviarPostJson(
                url,
                solicitud,
                RespuestaOllama.class);
        return new RespuestaGenerada(respuesta.respuesta());
    }
}
