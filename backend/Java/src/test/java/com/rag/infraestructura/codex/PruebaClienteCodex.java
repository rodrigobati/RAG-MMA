package com.rag.infraestructura.codex;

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

import static org.junit.jupiter.api.Assertions.*;

class PruebaClienteCodex {
    private ObjectMapper conversor = new ObjectMapper();

    @Test
    void enviaLaInstruccionAlServicioPrivadoYConservaLaRespuestaConCitas() {
        var cliente = clienteCon(cadena -> {
            assertEquals("http://localhost:11435/generar", cadena.request().url().toString());
            assertEquals("Bearer token-local-ficticio", cadena.request().header("Authorization"));
            var bytes = new Buffer();
            cadena.request().body().writeTo(bytes);
            var cuerpo = conversor.readTree(bytes.readUtf8());
            assertEquals("Pregunta nueva y contexto", cuerpo.path("instruccion").asText());
            assertEquals(1, cuerpo.size());
            return responder(cadena, 200, "{\"contenido\":\"Actualizar aun con mitigaciones. [C1]\"}");
        });
        assertEquals("Actualizar aun con mitigaciones. [C1]", cliente.generarRespuesta("Pregunta nueva y contexto").contenido());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"contenido\":null}", "{\"contenido\":123}", "null"})
    void rechazaRespuestasSinTexto(String cuerpo) {
        var cliente = clienteCon(cadena -> responder(cadena, 200, cuerpo));
        var error = assertThrows(ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("consulta"));
        assertEquals("Codex no devolvió contenido de texto", error.getMessage());
    }

    @Test
    void conservaTextoVacioParaLaAlternativaDocumentalExistente() {
        assertEquals("", clienteCon(cadena -> responder(cadena, 200, "{\"contenido\":\"\"}"))
                .generarRespuesta("consulta").contenido());
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 429, 502})
    void propagaFalloSinReintentarNiExponerContenido(int codigo) {
        var llamadas = new int[1];
        var cliente = clienteCon(cadena -> {
            llamadas[0]++;
            return responder(cadena, codigo, "contenido-privado");
        });
        var error = assertThrows(ExcepcionServicioExterno.class, () -> cliente.generarRespuesta("consulta"));
        assertEquals("Codex", error.servicio());
        assertEquals(codigo, error.estadoServicioExterno());
        assertFalse(error.getMessage().contains("contenido-privado"));
        assertEquals(1, llamadas[0]);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://api.openai.com/v1/responses", "http://ejemplo.com/generar", "http:/generar", "ruta-relativa"})
    void soloAdmiteElServicioLocal(String url) {
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteCodex(new OkHttpClient(), conversor, url, "token-local-ficticio"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "token\ninvalido"})
    void requiereUnTokenLocalValido(String token) {
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteCodex(new OkHttpClient(), conversor, "http://localhost:11435/generar", token));
    }

    private ClienteCodex clienteCon(Interceptor interceptor) {
        return new ClienteCodex(new OkHttpClient.Builder().addInterceptor(interceptor).build(), conversor,
                "http://localhost:11435/generar", "token-local-ficticio");
    }

    private Response responder(Interceptor.Chain cadena, int codigo, String cuerpo) {
        return new Response.Builder().request(cadena.request()).protocol(Protocol.HTTP_1_1)
                .code(codigo).message("respuesta de prueba")
                .body(ResponseBody.create(cuerpo, MediaType.get("application/json"))).build();
    }
}
