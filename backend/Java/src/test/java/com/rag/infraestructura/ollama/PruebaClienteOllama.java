package com.rag.infraestructura.ollama;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ollama.dto.RespuestaOllama;
import com.rag.infraestructura.ollama.dto.SolicitudOllama;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaClienteOllama {
    @Mock
    private ClienteHttp clienteHttp;

    @Test
    void traduceElContratoDeOllamaAlModeloDeLaAplicacion()
            throws Exception {
        when(clienteHttp.enviarPostJson(
                eq("http://ollama/api/generate"),
                any(SolicitudOllama.class),
                eq(RespuestaOllama.class)))
                .thenReturn(new RespuestaOllama(
                        "llama3.1",
                        "Respuesta generada"));
        ClienteOllama cliente = new ClienteOllama(
                clienteHttp,
                "http://ollama/api/generate",
                "llama3.1");

        RespuestaGenerada respuesta =
                cliente.generarRespuesta("Instrucción");

        assertEquals("Respuesta generada", respuesta.contenido());
        ArgumentCaptor<SolicitudOllama> captor =
                ArgumentCaptor.forClass(SolicitudOllama.class);
        verify(clienteHttp).enviarPostJson(
                eq("http://ollama/api/generate"),
                captor.capture(),
                eq(RespuestaOllama.class));
        assertEquals("llama3.1", captor.getValue().modelo());
        assertEquals("Instrucción", captor.getValue().instruccion());
        assertFalse(captor.getValue().transmitir());

        JsonNode solicitudJson = new ObjectMapper()
                .valueToTree(captor.getValue());
        assertEquals(3, solicitudJson.size());
        assertEquals("llama3.1", solicitudJson.path("model").asText());
        assertEquals("Instrucción", solicitudJson.path("prompt").asText());
        assertFalse(solicitudJson.path("stream").asBoolean());
    }
}
