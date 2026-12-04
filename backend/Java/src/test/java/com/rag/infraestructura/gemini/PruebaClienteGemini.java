package com.rag.infraestructura.gemini;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.error.ExcepcionServicioExterno;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PruebaClienteGemini {
    private static final String CLAVE = "clave-ficticia.con-punto";
    private static final String MODELO = "modelo-ficticio";
    private final ObjectMapper conversor = new ObjectMapper();

    @Test
    void enviaLaClaveEnLaCabeceraYExtraeElTextoDelModelo() {
        ClienteGemini cliente = clienteCon(cadena -> {
            var solicitud = cadena.request();
            assertEquals("POST", solicitud.method());
            assertEquals("https://generativelanguage.googleapis.com/v1beta/interactions", solicitud.url().toString());
            assertEquals(CLAVE, solicitud.header("x-goog-api-key"));
            assertEquals("2026-05-20", solicitud.header("Api-Revision"));
            Buffer bytes = new Buffer();
            solicitud.body().writeTo(bytes);
            JsonNode cuerpo = conversor.readTree(bytes.readUtf8());
            assertEquals(MODELO, cuerpo.path("model").asText());
            assertEquals("¿Qué dice el documento?", cuerpo.path("input").asText());
            assertTrue(cuerpo.path("store").isBoolean());
            assertFalse(cuerpo.path("store").asBoolean());
            assertEquals("low", cuerpo.path("generation_config").path("thinking_level").asText());
            assertFalse(cuerpo.toString().contains(CLAVE));

            return responder(cadena, 200, """
                    {"status":"completed","steps":[
                      {"type":"thought","content":[{"type":"text","text":"Análisis interno"}]},
                      {"type":"model_output","content":[
                        {"type":"text","text":"El módulo está"},
                        {"type":"image","mime_type":"image/png"},
                        {"type":"text","text":" habilitado. [C1]"}
                      ]}
                    ]}
                    """);
        });

        assertEquals("El módulo está habilitado. [C1]",
                cliente.generarRespuesta("¿Qué dice el documento?").contenido());
    }

    @ParameterizedTest
    @CsvSource(value = {
            "{\"status\":\"failed\",\"steps\":[]} | Gemini no completó la respuesta",
            "{\"status\":\"completed\",\"steps\":[]} | Gemini no devolvió contenido de texto"
    }, delimiter = '|')
    void traduceLasRespuestasIncompletasOSinTexto(String cuerpo, String mensaje) {
        ClienteGemini cliente = clienteCon(cadena -> responder(cadena, 200, cuerpo));

        ExcepcionServicioExterno fallo = assertThrows(
                ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("instrucción"));
        assertEquals("Gemini", fallo.servicio());
        assertEquals(mensaje, fallo.getMessage());
    }

    @Test
    void traduceElLimiteDeCuotaSinExponerElCuerpo() {
        ClienteGemini cliente = clienteCon(cadena -> responder(cadena, 429, CLAVE));

        ExcepcionServicioExterno fallo = assertThrows(
                ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("instrucción"));
        assertEquals("Gemini", fallo.servicio());
        assertEquals(429, fallo.estadoServicioExterno());
        assertEquals("Gemini respondió con estado HTTP 429", fallo.getMessage());
        assertNull(fallo.getCause());
    }

    @Test
    void rechazaCaracteresInvalidosDeLaClaveSinExponerSuValor() {
        IllegalArgumentException fallo = assertThrows(IllegalArgumentException.class,
                () -> new ClienteGemini(new OkHttpClient(), conversor, MODELO, "clave\ninvalida"));
        assertEquals("GEMINI_API_KEY contiene caracteres inválidos", fallo.getMessage());
    }

    private ClienteGemini clienteCon(Interceptor interceptor) {
        OkHttpClient cliente = new OkHttpClient.Builder().addInterceptor(interceptor).build();
        return new ClienteGemini(cliente, conversor, MODELO, CLAVE);
    }

    private Response responder(Interceptor.Chain cadena, int estado, String cuerpo) {
        return new Response.Builder()
                .request(cadena.request())
                .protocol(Protocol.HTTP_1_1)
                .code(estado)
                .message("respuesta simulada")
                .body(ResponseBody.create(cuerpo, MediaType.get("application/json")))
                .build();
    }
}
