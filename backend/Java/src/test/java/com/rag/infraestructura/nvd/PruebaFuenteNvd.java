package com.rag.infraestructura.nvd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.infraestructura.ClienteHttp;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaFuenteNvd {

    @Mock
    private OkHttpClient clienteOkHttp;
    @Mock
    private Call llamada;

    private ObjectMapper conversorJson;
    private Fuente fuente;

    @BeforeEach
    void preparar() {
        conversorJson = new ObjectMapper();
        fuente = new FuenteNvd(new ClienteHttp(clienteOkHttp, conversorJson),
                "https://services.nvd.nist.gov/rest/json/cves/2.0");
    }

    @Test
    void obtieneElDocumentoMedianteElContratoYConservaElRegistroCompleto() throws Exception {
        String json = registroSintetico();
        responder(200, json);

        DocumentoFuente documento = fuente.obtenerDocumento("CVE-2026-12345").orElseThrow();

        assertEquals("CVE-2026-12345", documento.identificador());
        assertEquals("https://nvd.nist.gov/vuln/detail/CVE-2026-12345", documento.referencia());
        assertEquals(java.time.LocalDateTime.parse("2026-11-30T12:00:00"),
                documento.datosCve().orElseThrow().publicacion());
        assertEquals(java.time.LocalDateTime.parse("2026-12-01T12:00:00"),
                documento.datosCve().orElseThrow().modificacion());
        assertEquals(conversorJson.readTree(json).path("vulnerabilities").get(0).path("cve"),
                conversorJson.readTree(documento.contenido()));
        Request solicitud = solicitudEnviada();
        assertEquals("GET", solicitud.method());
        assertNull(solicitud.body());
        assertEquals("/rest/json/cves/2.0", solicitud.url().encodedPath());
        assertEquals(1, solicitud.url().querySize());
        assertEquals("CVE-2026-12345", solicitud.url().queryParameter("cveIds"));
        assertNull(solicitud.url().queryParameter("cveId"));
    }

    @Test
    void informaAusenciaSoloConUnaRespuestaVaciaConsistente() throws Exception {
        responder(200, "{\"totalResults\":0,\"vulnerabilities\":[]}");

        assertTrue(fuente.obtenerDocumento("CVE-2026-12345").isEmpty());
    }

    @Test
    void conservaLosRegistrosRechazadosSinInterpretarlosComoAusentes() throws Exception {
        JsonNode registro = conversorJson.readTree(registroSintetico());
        ((com.fasterxml.jackson.databind.node.ObjectNode) registro.path("vulnerabilities")
                .get(0).path("cve")).put("vulnStatus", "Rejected");
        responder(200, registro.toString());

        DocumentoFuente documento = fuente.obtenerDocumento("CVE-2026-12345").orElseThrow();

        assertEquals("Rejected", conversorJson.readTree(documento.contenido()).path("vulnStatus").asText());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "CVE-2026-123", "CVE-26-12345", "cve-2026-12345", "CVE-2026-12345&otro=1"})
    void rechazaIdentificadoresInvalidosSinConsultarHttp(String identificador) {
        assertThrows(IllegalArgumentException.class, () -> fuente.obtenerDocumento(identificador));
        verifyNoInteractions(clienteOkHttp);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "null", "[]", "{}",
            "{\"totalResults\":null,\"vulnerabilities\":[]}",
            "{\"totalResults\":\"0\",\"vulnerabilities\":[]}",
            "{\"totalResults\":0.0,\"vulnerabilities\":[]}",
            "{\"totalResults\":2147483648,\"vulnerabilities\":[]}",
            "{\"totalResults\":0,\"vulnerabilities\":null}",
            "{\"totalResults\":0,\"vulnerabilities\":{}}",
            "{\"totalResults\":-1,\"vulnerabilities\":[]}",
            "{\"totalResults\":0,\"vulnerabilities\":[{\"cve\":{}}]}",
            "{\"totalResults\":1,\"vulnerabilities\":[]}",
            "{\"totalResults\":2,\"vulnerabilities\":[{\"cve\":{}}]}",
            "{\"totalResults\":1,\"vulnerabilities\":[{},{}]}",
            "{\"totalResults\":1,\"vulnerabilities\":[{}]}",
            "{\"totalResults\":1,\"vulnerabilities\":[{\"cve\":null}]}",
            "{\"totalResults\":1,\"vulnerabilities\":[{\"cve\":{\"id\":\"CVE-2026-99999\"}}]}"
    })
    void unaRespuestaInconsistenteEsUnFalloYNoUnaAusencia(String json) throws Exception {
        responder(200, json);

        ExcepcionServicioExterno error = assertThrows(ExcepcionServicioExterno.class,
                () -> fuente.obtenerDocumento("CVE-2026-12345"));

        assertEquals("NVD", error.servicio());
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 404, 429, 500, 503})
    void conservaLosErroresHttpComoFallosDeLaFuente(int estado) throws Exception {
        responder(estado, "respuesta de error");

        ExcepcionServicioExterno error = assertThrows(ExcepcionServicioExterno.class,
                () -> fuente.obtenerDocumento("CVE-2026-12345"));

        assertEquals(estado, error.estadoServicioExterno());
    }

    @Test
    void unFalloDeComunicacionNoSeConvierteEnDocumentoAusente() throws Exception {
        IOException causa = new IOException("sin conexión simulada");
        when(clienteOkHttp.newCall(any(Request.class))).thenReturn(llamada);
        when(llamada.execute()).thenThrow(causa);

        ExcepcionServicioExterno error = assertThrows(ExcepcionServicioExterno.class,
                () -> fuente.obtenerDocumento("CVE-2026-12345"));

        assertSame(causa, error.getCause());
    }

    @ParameterizedTest
    @ValueSource(strings = {"no es json", ""})
    void unaRespuestaIlegibleEsUnFallo(String json) throws Exception {
        responder(200, json);

        assertThrows(ExcepcionServicioExterno.class,
                () -> fuente.obtenerDocumento("CVE-2026-12345"));
    }

    @Test
    void rechazaLaConfiguracionDeUnClienteNuloOUnaUrlInvalida() {
        assertThrows(NullPointerException.class, () -> new FuenteNvd(null, "https://example.invalid"));
        assertThrows(IllegalArgumentException.class,
                () -> new FuenteNvd(new ClienteHttp(clienteOkHttp, conversorJson), "url inválida"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"42", "false", "\"ayer\"", "\"2021-02-30T00:00:00\""})
    void unaFechaInvalidaNoSeConvierteEnDesconocida(String valor) throws Exception {
        responder(200, "{\"totalResults\":1,\"vulnerabilities\":[{\"cve\":{\"id\":\"CVE-2026-12345\",\"published\":"
                + valor + "}}]}");
        assertThrows(ExcepcionServicioExterno.class, () -> fuente.obtenerDocumento("CVE-2026-12345"));
    }

    @Test
    void conservaFechasAusentesComoDesconocidas() throws Exception {
        responder(200, "{\"totalResults\":1,\"vulnerabilities\":[{\"cve\":{\"id\":\"CVE-2026-12345\",\"published\":null}}]}");
        var datos = fuente.obtenerDocumento("CVE-2026-12345").orElseThrow().datosCve().orElseThrow();
        assertNull(datos.publicacion());
        assertNull(datos.modificacion());
    }

    private String registroSintetico() throws IOException {
        try (var entrada = getClass().getResourceAsStream("/nvd/registro-sintetico.json")) {
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void responder(int estado, String json) throws IOException {
        when(clienteOkHttp.newCall(any(Request.class))).thenReturn(llamada);
        when(llamada.execute()).thenReturn(new Response.Builder()
                .request(new Request.Builder().url("https://example.invalid/nvd").build())
                .protocol(Protocol.HTTP_1_1).code(estado).message("Prueba")
                .body(ResponseBody.create(json, MediaType.get("application/json"))).build());
    }

    private Request solicitudEnviada() {
        ArgumentCaptor<Request> solicitud = ArgumentCaptor.forClass(Request.class);
        verify(clienteOkHttp).newCall(solicitud.capture());
        return solicitud.getValue();
    }
}
