package com.rag.infraestructura.openai;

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
import org.junit.jupiter.params.provider.ValueSource;

import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PruebaClienteOpenAI {
    private static final String CLAVE = "clave-ficticia";
    private static final String MODELO = "modelo-ficticio";
    private static final MediaType JSON = MediaType.get("application/json");
    private final ObjectMapper conversor = new ObjectMapper();

    @Test
    void enviaUnaSolicitudAutenticadaYDevuelveSoloElTextoFinal() {
        ClienteOpenAI cliente = clienteCon(cadena -> {
            var solicitud = cadena.request();
            assertEquals("POST", solicitud.method());
            assertEquals("https://api.openai.com/v1/responses", solicitud.url().toString());
            assertEquals("Bearer " + CLAVE, solicitud.header("Authorization"));
            assertEquals("application/json; charset=utf-8", solicitud.body().contentType().toString());
            Buffer bytes = new Buffer();
            solicitud.body().writeTo(bytes);
            JsonNode cuerpo = conversor.readTree(bytes.readUtf8());
            assertEquals(MODELO, cuerpo.path("model").asText());
            assertEquals("¿Qué dice el documento?", cuerpo.path("input").asText());
            assertTrue(cuerpo.path("store").isBoolean());
            assertFalse(cuerpo.path("store").asBoolean());
            assertFalse(cuerpo.toString().contains(CLAVE));

            return responder(cadena, 200, """
                    {"status":"completed","output":[
                      {"type":"reasoning","summary":[]},
                      {"type":"message","phase":"commentary","content":[
                        {"type":"output_text","text":"Voy a analizar el contexto."}
                      ]},
                      {"type":"message","phase":"final_answer","content":[
                        {"type":"output_text","text":"Tiene buena defensa"},
                        {"type":"output_text","text":" de derribos. [C1]"}
                      ]}
                    ]}
                    """);
        });

        assertEquals("Tiene buena defensa de derribos. [C1]",
                cliente.generarRespuesta("¿Qué dice el documento?").contenido());
    }

    @Test
    void conservaElTextoVacioParaLaAlternativaDeLaAplicacion() {
        ClienteOpenAI cliente = clienteCon(cadena -> responder(cadena, 200, """
                {"status":"completed","output":[
                  {"type":"message","content":[{"type":"output_text","text":""}]}
                ]}
                """));

        assertEquals("", cliente.generarRespuesta("instrucción").contenido());
    }

    @ParameterizedTest
    @ValueSource(ints = {307, 401, 403, 429, 500})
    void traduceLosEstadosHttpSinExponerElCuerpo(int estado) {
        ClienteOpenAI cliente = clienteCon(cadena -> responder(cadena, estado, """
                {"error":{"message":"clave-ficticia y texto privado"}}
                """));

        ExcepcionServicioExterno fallo = assertThrows(
                ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("texto privado"));
        assertEquals("OpenAI", fallo.servicio());
        assertEquals(estado, fallo.estadoServicioExterno());
        assertEquals("OpenAI respondió con estado HTTP " + estado, fallo.getMessage());
        assertNull(fallo.getCause());
    }

    @Test
    void rechazaUnaRespuestaIncompletaAunqueIncluyaTexto() {
        comprobarFallo("""
                {"status":"incomplete","output":[
                  {"type":"message","content":[{"type":"output_text","text":"texto cortado"}]}
                ]}
                """, "OpenAI no completó la respuesta");
    }

    @Test
    void rechazaUnaRespuestaSinTexto() {
        comprobarFallo("""
                {"status":"completed","output":[
                  {"type":"message","content":[{"type":"output_text","text":null}]}
                ]}
                """, "OpenAI no devolvió contenido de texto");
    }

    @Test
    void reconoceUnaNegativaDelModelo() {
        comprobarFallo("""
                {"status":"completed","output":[
                  {"type":"message","content":[{"type":"refusal","refusal":"contenido privado"}]}
                ]}
                """, "OpenAI rechazó generar una respuesta");
    }

    @Test
    void traduceJsonInvalidoSinExponerElCuerpo() {
        comprobarFallo("clave-ficticia", "No se pudo completar la solicitud a OpenAI");
    }

    @Test
    void traduceElTiempoDeEsperaSinExponerLaCausa() {
        ClienteOpenAI cliente = clienteCon(cadena -> {
            throw new SocketTimeoutException("detalle interno");
        });

        ExcepcionServicioExterno fallo = assertThrows(
                ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("instrucción"));
        assertEquals("No se pudo completar la solicitud a OpenAI", fallo.getMessage());
        assertNull(fallo.getCause());
    }

    @Test
    void rechazaCaracteresInvalidosDeLaClaveSinExponerSuValor() {
        IllegalArgumentException fallo = assertThrows(IllegalArgumentException.class,
                () -> new ClienteOpenAI(new OkHttpClient(), conversor, MODELO, "clave\ninvalida"));
        assertEquals("OPENAI_API_KEY contiene caracteres inválidos", fallo.getMessage());
    }

    private ClienteOpenAI clienteCon(Interceptor interceptor) {
        OkHttpClient cliente = new OkHttpClient.Builder().addInterceptor(interceptor).build();
        return new ClienteOpenAI(cliente, conversor, MODELO, CLAVE);
    }

    private void comprobarFallo(String cuerpo, String mensaje) {
        ClienteOpenAI cliente = clienteCon(cadena -> responder(cadena, 200, cuerpo));
        ExcepcionServicioExterno fallo = assertThrows(
                ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("instrucción"));
        assertEquals("OpenAI", fallo.servicio());
        assertEquals(mensaje, fallo.getMessage());
        assertNull(fallo.getCause());
    }

    private Response responder(Interceptor.Chain cadena, int estado, String cuerpo) {
        return new Response.Builder()
                .request(cadena.request())
                .protocol(Protocol.HTTP_1_1)
                .code(estado)
                .message("respuesta simulada")
                .body(ResponseBody.create(cuerpo, JSON))
                .build();
    }
}
