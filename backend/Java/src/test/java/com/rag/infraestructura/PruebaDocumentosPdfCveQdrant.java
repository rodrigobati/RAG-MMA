package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PruebaDocumentosPdfCveQdrant {
    private ObjectMapper json = new ObjectMapper();
    private ClienteHttp http;
    private ClienteQdrant cliente;

    @BeforeEach
    void preparar() {
        http = mock(ClienteHttp.class);
        cliente = new ClienteQdrant("http://qdrant:6333", "documentos", 384, "Cosine",
                0.2, true, 1.2, 0.75, 10, http);
    }

    @Test
    void sinIdentificadoresNoConsultaQdrant() throws Exception {
        assertTrue(cliente.buscarDocumentosPdfPorCve(List.of()).isEmpty());
        verifyNoInteractions(http);
    }

    @Test
    void exigeMencionLiteralPaginaPdfEIdentidadYEliminaDuplicados() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenReturn(respuesta(null,
                punto("pdf", 1, "Aviso CVE-2024-3400."),
                punto("pdf", 2, "Referencia CVE-2024-3400"),
                punto("otro-pdf", 1, "cve-2023-4966"),
                punto("nvd", null, "CVE-2024-3400"),
                punto("sin-pagina", 0, "CVE-2024-3400"),
                punto("", 1, "CVE-2024-3400"),
                punto("otro-numero", 1, "CVE-2024-34000"),
                punto("solo-tokens", 1, "CVE-2024 y puerto 3400"),
                punto("sin-texto", 1, "")));

        assertEquals(List.of("pdf", "otro-pdf"),
                cliente.buscarDocumentosPdfPorCve(List.of("CVE-2024-3400", "CVE-2023-4966")));

        var argumento = ArgumentCaptor.forClass(Object.class);
        verify(http).enviarPostJson(eq("http://qdrant:6333/collections/documentos/points/scroll?timeout=10"),
                argumento.capture(), eq(JsonNode.class));
        JsonNode cuerpo = json.valueToTree(argumento.getValue());
        assertFalse(cuerpo.path("with_vector").asBoolean());
        assertEquals(1, cuerpo.at("/filter/must/0/range/gte").asInt());
        assertEquals("page", cuerpo.at("/filter/must/0/key").asText());
        assertEquals("CVE-2024-3400", cuerpo.at("/filter/should/0/match/text").asText());
        assertEquals(2, cuerpo.at("/filter/should").size());
    }

    @Test
    void recorreTodasLasPaginasDeCoincidencias() throws Exception {
        String offset = "12cd217f-053b-44b4-8f08-1ef076a5cb94";
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(respuesta(offset, punto("pdf-1", 1, "CVE-2024-3400")),
                            respuesta(null, punto("pdf-2", 1, "CVE-2024-3400")));

        assertEquals(List.of("pdf-1", "pdf-2"), cliente.buscarDocumentosPdfPorCve(List.of("CVE-2024-3400")));

        var argumento = ArgumentCaptor.forClass(Object.class);
        verify(http, times(2)).enviarPostJson(anyString(), argumento.capture(), eq(JsonNode.class));
        JsonNode primero = json.valueToTree(argumento.getAllValues().get(0));
        JsonNode segundo = json.valueToTree(argumento.getAllValues().get(1));
        assertFalse(primero.has("offset"));
        assertEquals(offset, segundo.path("offset").asText());
    }

    @Test
    void noConfundeUnaRespuestaInvalidaConAusenciaDePdf() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenReturn(json.createObjectNode());

        assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.buscarDocumentosPdfPorCve(List.of("CVE-2024-3400")));
    }

    @Test
    void unaListaVaciaDeCoincidenciasEsUnaAusenciaValida() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenReturn(respuesta(null));
        assertTrue(cliente.buscarDocumentosPdfPorCve(List.of("CVE-2099-9999")).isEmpty());
    }

    private ObjectNode punto(String documento, Integer pagina, String texto) {
        ObjectNode punto = json.createObjectNode();
        ObjectNode carga = punto.putObject("payload");
        carga.put("doc_id", documento);
        carga.put("page", pagina);
        carga.put("text", texto);
        return punto;
    }

    private ObjectNode respuesta(String siguiente, ObjectNode... puntos) {
        ObjectNode respuesta = json.createObjectNode();
        ObjectNode resultado = respuesta.putObject("result");
        var lista = resultado.putArray("points");
        for (ObjectNode punto : puntos) {
            lista.add(punto);
        }
        if (siguiente != null) {
            resultado.put("next_page_offset", siguiente);
        }
        return respuesta;
    }
}
