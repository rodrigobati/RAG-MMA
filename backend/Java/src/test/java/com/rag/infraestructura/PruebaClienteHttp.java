package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.error.ExcepcionServicioExterno;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaClienteHttp {

    @Mock
    private OkHttpClient clienteOkHttp;
    @Mock
    private Call llamada;

    private ClienteHttp cliente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(clienteOkHttp, new ObjectMapper());
        when(clienteOkHttp.newCall(any(Request.class)))
                .thenReturn(llamada);
    }

    @Test
    void enviaPostYConvierteLaRespuestaJson() throws Exception {
        when(llamada.execute()).thenReturn(respuesta(200, "{\"valor\":7}"));

        JsonNode resultado = cliente.enviarPostJson(
                "http://servicio/api",
                Map.of("consulta", "texto"),
                JsonNode.class);

        assertEquals(7, resultado.path("valor").asInt());
        assertEquals("POST", solicitudEnviada().method());
    }

    @Test
    void enviaPutYConvierteLaRespuestaJson() throws Exception {
        when(llamada.execute()).thenReturn(respuesta(200, "{\"ok\":true}"));

        JsonNode resultado = cliente.enviarPutJson(
                "http://servicio/recurso",
                Map.of("valor", 1),
                JsonNode.class);

        assertTrue(resultado.path("ok").asBoolean());
        assertEquals("PUT", solicitudEnviada().method());
    }

    @Test
    void enviaGetSinCuerpoYConvierteLaRespuestaJson() throws Exception {
        when(llamada.execute()).thenReturn(respuesta(200, "{\"dimensiones\":384}"));

        JsonNode resultado = cliente.obtenerJson(
                "http://servicio/recurso",
                JsonNode.class);

        Request solicitud = solicitudEnviada();
        assertEquals(384, resultado.path("dimensiones").asInt());
        assertEquals("GET", solicitud.method());
        assertNull(solicitud.body());
    }

    @Test
    void informaEstadoHttpYServicioEnUnaRespuestaFallida() throws Exception {
        when(llamada.execute()).thenReturn(
                respuesta(503, "x".repeat(600)));

        ExcepcionServicioExterno error = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPostJson(
                        "http://qdrant:6333/collections",
                        Map.of(),
                        JsonNode.class));

        assertEquals("Qdrant", error.servicio());
        assertEquals(503, error.estadoServicioExterno());
    }

    @Test
    void identificaUnServicioExternoGenerico() throws Exception {
        when(llamada.execute()).thenReturn(respuesta(400, "solicitud inválida"));

        ExcepcionServicioExterno error = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPutJson(
                        "http://desconocido/api",
                        Map.of(),
                        JsonNode.class));

        assertEquals("el servicio externo", error.servicio());
        assertEquals(400, error.estadoServicioExterno());
    }

    @Test
    void traduceFalloDeRedAlGenerarVectores() throws Exception {
        IOException causa = new IOException("sin conexión");
        when(llamada.execute()).thenThrow(causa);

        ExcepcionServicioExterno error = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPostJson(
                        "http://localhost:9000/generar-vectores",
                        Map.of(),
                        JsonNode.class));

        assertEquals("el servicio de vectores semánticos", error.servicio());
        assertSame(causa, error.getCause());
        assertTrue(error.getMessage().contains("procesar la respuesta"));
    }

    @Test
    void traduceFalloDeRedAlInvocarOllamaComoTexto() throws Exception {
        IOException causa = new IOException("sin conexión");
        when(llamada.execute()).thenThrow(causa);

        ExcepcionServicioExterno error = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPost(
                        "http://ollama:11434/api/generate",
                        Map.of()));

        assertEquals("Ollama", error.servicio());
        assertSame(causa, error.getCause());
        assertTrue(error.getMessage().contains("contactar"));
    }

    @Test
    void traduceUnaRespuestaJsonInvalida() throws Exception {
        when(llamada.execute()).thenReturn(respuesta(200, "no es json"));

        ExcepcionServicioExterno error = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPostJson(
                        "http://localhost/api",
                        Map.of(),
                        JsonNode.class));

        assertEquals("el servicio externo", error.servicio());
        assertTrue(error.getMessage().contains("procesar la respuesta"));
    }

    @Test
    void devuelveComoTextoUnaRespuestaExitosa() throws Exception {
        when(llamada.execute()).thenReturn(respuesta(200, "respuesta directa"));

        String resultado = cliente.enviarPost(
                "http://servicio/api",
                Map.of("pregunta", "texto"));

        assertEquals("respuesta directa", resultado);
    }

    @Test
    void contemplaRespuestasHttpSinCuerpo() throws Exception {
        when(llamada.execute()).thenReturn(respuestaSinCuerpo(200), respuestaSinCuerpo(200));

        assertThrows(IllegalStateException.class,
                () -> cliente.enviarPost("http://servicio/api", Map.of()));
        assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.enviarPostJson("http://servicio/api", Map.of(), JsonNode.class));
    }

    @Test
    void identificaServiciosTambienPorSuPuerto() throws Exception {
        when(llamada.execute()).thenThrow(new IOException("sin conexión"));

        ExcepcionServicioExterno qdrant = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPostJson(
                        "http://localhost:6333/api", Map.of(), JsonNode.class));
        ExcepcionServicioExterno vectores = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPostJson(
                        "http://localhost:9000/api", Map.of(), JsonNode.class));
        ExcepcionServicioExterno ollama = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.enviarPost("http://localhost:11434/api", Map.of()));

        assertEquals("Qdrant", qdrant.servicio());
        assertEquals("el servicio de vectores semánticos", vectores.servicio());
        assertEquals("Ollama", ollama.servicio());
    }

    private Request solicitudEnviada() {
        ArgumentCaptor<Request> captor = ArgumentCaptor.forClass(Request.class);
        verify(clienteOkHttp).newCall(captor.capture());
        return captor.getValue();
    }

    private Response respuesta(int estado, String cuerpo) {
        Request solicitud = new Request.Builder()
                .url("http://respuesta.test")
                .build();
        return new Response.Builder()
                .request(solicitud)
                .protocol(Protocol.HTTP_1_1)
                .code(estado)
                .message("estado")
                .body(ResponseBody.create(
                        cuerpo,
                        MediaType.parse("application/json")))
                .build();
    }

    private Response respuestaSinCuerpo(int estado) {
        Request solicitud = new Request.Builder()
                .url("http://respuesta.test")
                .build();
        return new Response.Builder()
                .request(solicitud)
                .protocol(Protocol.HTTP_1_1)
                .code(estado)
                .message("estado")
                .build();
    }

}
