package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaClienteQdrant {
    private static final String URL_QDRANT = "http://qdrant:6333";
    private static final String URL_COLECCION = URL_QDRANT + "/collections/documentos";

    @Mock
    private ClienteHttp http;

    private ClienteQdrant cliente;
    private final ObjectMapper conversorJson = new ObjectMapper();

    @BeforeEach
    void preparar() {
        cliente = new ClienteQdrant(
                "http://qdrant:6333",
                "documentos",
                384,
                "Cosine",
                0.2,
                false, 1.2, 0.75, 10,
                http);
    }

    @Test
    void conflictoPorColeccionExistenteEsIdempotente() throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(anyString(), eq(JsonNode.class)))
                .thenReturn(configuracionColeccion(384, "Cosine"));

        assertDoesNotThrow(cliente::inicializar);

        verify(http).obtenerJson(
                "http://qdrant:6333/collections/documentos",
                JsonNode.class);
    }

    @Test
    void rechazaUnaColeccionConDimensionesDiferentes() throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(anyString(), eq(JsonNode.class)))
                .thenReturn(configuracionColeccion(768, "Cosine"));

        ExcepcionServicioExterno excepcion = assertThrows(
                ExcepcionServicioExterno.class,
                cliente::inicializar);

        assertTrue(excepcion.getMessage().contains("768 dimensiones"));
        assertTrue(excepcion.getMessage().contains("esperaban 384"));
    }

    @Test
    void rechazaUnaColeccionConDistanciaDiferente() throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(anyString(), eq(JsonNode.class)))
                .thenReturn(configuracionColeccion(384, "Dot"));

        ExcepcionServicioExterno excepcion = assertThrows(
                ExcepcionServicioExterno.class,
                cliente::inicializar);

        assertTrue(excepcion.getMessage().contains("distancia Dot"));
        assertTrue(excepcion.getMessage().contains("esperaba Cosine"));
    }

    @Test
    void rechazaUnaConfiguracionDeColeccionIncompleta() throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(anyString(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode());

        ExcepcionServicioExterno excepcion = assertThrows(
                ExcepcionServicioExterno.class,
                cliente::inicializar);

        assertTrue(excepcion.getMessage().contains(
                "no se pudo determinar su cantidad de dimensiones"));
    }

    @Test
    void propagaFalloDeDependenciaAlCrearColeccion() throws Exception {
        ExcepcionServicioExterno fallo = new ExcepcionServicioExterno("Qdrant", "no disponible", 503);
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class))).thenThrow(fallo);

        ExcepcionServicioExterno excepcionLanzada = assertThrows(
                ExcepcionServicioExterno.class,
                cliente::inicializar);

        assertSame(fallo, excepcionLanzada);
    }

    @Test
    void noConvierteFalloDeBusquedaEnResultadosVacios() throws Exception {
        ExcepcionServicioExterno fallo = new ExcepcionServicioExterno("Qdrant", "no disponible");
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenThrow(fallo);

        ExcepcionServicioExterno excepcionLanzada = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.buscar(
                        new float[] { 1, 2, 3, 4, 5 },
                        3,
                        List.of()));

        assertSame(fallo, excepcionLanzada);
    }

    @Test
    @SuppressWarnings("unchecked")
    void guardarUsaIdPuntoEstableDesdeUbicacionDocumento()
            throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class))).thenReturn(conversorJson.createObjectNode());

        cliente.guardar(List.of(fragmentoVectorizado("documento-a-profile")));

        ArgumentCaptor<Object> captorCuerpo = ArgumentCaptor.forClass(Object.class);
        verify(http).enviarPutJson(
                eq("http://qdrant:6333/collections/documentos/points?wait=true"),
                captorCuerpo.capture(),
                eq(JsonNode.class));

        Map<String, Object> cuerpo = (Map<String, Object>) captorCuerpo.getValue();
        Map<String, Object> lote = (Map<String, Object>) cuerpo.get("batch");
        List<String> ids = (List<String>) lote.get("ids");
        String esperado = UUID.nameUUIDFromBytes(
                "documento-a-profile:2:4".getBytes(StandardCharsets.UTF_8)).toString();

        assertEquals(List.of(esperado), ids);
    }

    @Test
    void creaLaColeccionCuandoNoExiste() throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode());

        assertDoesNotThrow(cliente::inicializar);
    }

    @Test
    void propagaUnConflictoSinEstadoHttp() throws Exception {
        ExcepcionServicioExterno fallo = new ExcepcionServicioExterno("Qdrant", "sin estado");
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class))).thenThrow(fallo);

        assertSame(fallo, assertThrows(
                ExcepcionServicioExterno.class,
                cliente::inicializar));
    }

    @Test
    void validaElIdentificadorAntesDeEliminarFragmentos() {
        assertThrows(IllegalArgumentException.class, () -> cliente.eliminarPorIdDocumento(null));
        assertThrows(IllegalArgumentException.class, () -> cliente.eliminarPorIdDocumento("   "));
    }

    @Test
    void eliminaLosFragmentosDeUnDocumentoValido() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode());

        cliente.eliminarPorIdDocumento("documento-a");

        verify(http).enviarPostJson(
                eq("http://qdrant:6333/collections/documentos/points/delete?wait=true"),
                any(),
                eq(JsonNode.class));
    }

    @Test
    void exigeIdentificadorDocumentalParaGenerarIdEstable() {
        FragmentoDocumental sinId = new FragmentoDocumental(
                " ", "aviso.pdf", 2, 4, 10, 30, "contenido");

        assertThrows(
                IllegalArgumentException.class,
                () -> cliente.guardar(List.of(
                        new FragmentoVectorizado(
                                sinId,
                                new float[] { 1f }))));
    }

    @Test
    void aceptaUnLoteVacio() throws Exception {
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode());

        cliente.guardar(List.of());

        verify(http).enviarPutJson(anyString(), any(), eq(JsonNode.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void buscaConFiltroYTambienAceptaUnaListaNula() throws Exception {
        com.fasterxml.jackson.databind.node.ObjectNode resultado = conversorJson.createObjectNode();
        resultado.putObject("result").putArray("points");
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenReturn(resultado);

        cliente.buscar(new float[] { 1, 2 }, 2, List.of("documento-a"));
        cliente.buscar(new float[] { 1, 2 }, 2, null);

        ArgumentCaptor<Object> cuerpos = ArgumentCaptor.forClass(Object.class);
        verify(http, org.mockito.Mockito.times(2))
                .enviarPostJson(anyString(), cuerpos.capture(), eq(JsonNode.class));
        Map<String, Object> cuerpoFiltrado = (Map<String, Object>) cuerpos.getAllValues().get(0);
        Map<String, Object> cuerpoSinFiltro = (Map<String, Object>) cuerpos.getAllValues().get(1);
        assertEquals(true, cuerpoFiltrado.containsKey("filter"));
        assertEquals(false, cuerpoSinFiltro.containsKey("filter"));
    }

    @Test
    void adaptaLaRespuestaDeQdrantAModelosDeAplicacion()
            throws Exception {
        JsonNode respuesta = conversorJson.readTree("""
                {
                  "result": {"points": [
                    {
                      "id": "punto-1",
                      "score": 0.91,
                      "payload": {
                        "doc_id": "documento-a",
                        "source_name": "documento-a.pdf",
                        "page": 2,
                        "chunk_index": 4,
                        "char_start": 10,
                        "char_end": 30,
                        "text": "contenido"
                      }
                    },
                    {
                      "id": "punto-2",
                      "score": 0.4,
                      "payload": {
                        "doc_id": "documento-b",
                        "source_name": "",
                        "page": 3,
                        "chunk_index": 1,
                        "char_start": null,
                        "char_end": "desconocido",
                        "text": "otro contenido"
                      }
                    }
                  ]}
                }
                """);
        when(http.enviarPostJson(
                anyString(), any(), eq(JsonNode.class)))
                .thenReturn(respuesta);

        List<FragmentoRecuperado> fragmentos = cliente.buscar(
                new float[] { 1, 2 },
                2,
                List.of());

        assertEquals(2, fragmentos.size());
        assertEquals("punto-1", fragmentos.get(0).idPunto());
        assertEquals("documento-a.pdf", fragmentos.get(0).nombreFuente());
        assertEquals(10, fragmentos.get(0).caracterInicio());
        assertEquals("documento-b", fragmentos.get(1).nombreFuente());
        assertEquals(null, fragmentos.get(1).caracterInicio());
        assertEquals(null, fragmentos.get(1).caracterFin());
    }

    @Test
    void rechazaUnaRespuestaDeBusquedaSinListaDeResultados()
            throws Exception {
        when(http.enviarPostJson(
                anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode());

        ExcepcionServicioExterno excepcion = assertThrows(
                ExcepcionServicioExterno.class,
                () -> cliente.buscar(
                        new float[] { 1, 2 },
                        2,
                        List.of()));

        assertTrue(excepcion.getMessage().contains(
                "respuesta de búsqueda inválida"));
    }

    @Test
    void bm25ValidaElIndiceYEnviaLaConsultaSinUmbralVectorial() throws Exception {
        var clienteLexico = clienteLexico();
        when(http.enviarPutJson(eq("http://qdrant:6333/collections/documentos"), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(URL_COLECCION, JsonNode.class)).thenReturn(coleccionConIndice(true));
        when(http.enviarPostJson(eq("http://qdrant:6333/collections/documentos/points/count?timeout=10"),
                any(), eq(JsonNode.class))).thenReturn(conversorJson.readTree("{\"result\":{\"count\":0}}"));
        when(http.enviarPostJson(eq("http://qdrant:6333/collections/documentos/points/query?timeout=10"),
                any(), eq(JsonNode.class))).thenReturn(conversorJson.readTree("{\"result\":{\"points\":[]}}"));

        clienteLexico.inicializar();
        assertTrue(clienteLexico.buscarLexico("TLS", 6, List.of("documento-a")).isEmpty());

        var cuerpo = ArgumentCaptor.forClass(Object.class);
        verify(http).enviarPostJson(eq("http://qdrant:6333/collections/documentos/points/query?timeout=10"),
                cuerpo.capture(), eq(JsonNode.class));
        JsonNode json = conversorJson.valueToTree(cuerpo.getValue());
        assertEquals("text", json.path("using").asText());
        assertEquals("TLS", json.at("/query/text/query").asText());
        assertEquals(1.2, json.at("/query/text/scoring/bm25/k").asDouble());
        assertEquals("documento-a", json.at("/filter/must/0/match/any/0").asText());
        assertTrue(json.path("score_threshold").isMissingNode());
    }

    @Test
    void bm25NoConsultaAntesDePrepararElIndiceNiTrasDetectarIncompatibilidad() throws Exception {
        var clienteLexico = clienteLexico();
        assertThrows(ExcepcionServicioExterno.class, () -> clienteLexico.buscarLexico("TLS", 6, List.of()));

        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(URL_COLECCION, JsonNode.class)).thenReturn(coleccionConIndice(false));

        var fallo = assertThrows(ExcepcionServicioExterno.class, clienteLexico::inicializar);
        assertTrue(fallo.getMessage().contains("configuración BM25 esperada"));
        assertThrows(ExcepcionServicioExterno.class, () -> clienteLexico.buscarLexico("TLS", 6, List.of()));
    }

    @Test
    void bm25FallaSiLaColeccionContienePuntosSinTexto() throws Exception {
        var clienteLexico = clienteLexico();
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        when(http.obtenerJson(URL_COLECCION, JsonNode.class)).thenReturn(coleccionConIndice(true));
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("{\"result\":{\"count\":1}}"));

        var fallo = assertThrows(ExcepcionServicioExterno.class, clienteLexico::inicializar);
        assertTrue(fallo.getMessage().contains("campo text"));
    }

    @Test
    void rechazaUnPuntoFueraDelFiltroEnLugarDeCitarlo() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("""
                        {"result":{"points":[{"id":1,"score":0.5,
                          "payload":{"doc_id":"otro","page":1,"chunk_index":0,"text":"pasaje"}}]}}
                        """));

        var fallo = assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.buscar(new float[]{1, 0}, 2, List.of("documento-a")));
        assertTrue(fallo.getMessage().contains("fuera del filtro"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"id", "score", "doc_id", "page", "chunk_index", "text"})
    void rechazaUnPuntoAlQueLeFaltaUnCampoObligatorio(String campo) throws Exception {
        var punto = (ObjectNode) conversorJson.readTree("""
                {"id":1,"score":0.5,"payload":{
                  "doc_id":"documento-a","page":1,"chunk_index":0,"text":"pasaje"}}
                """);
        if (punto.has(campo)) {
            punto.remove(campo);
        } else {
            ((ObjectNode) punto.path("payload")).remove(campo);
        }
        var respuesta = conversorJson.createObjectNode();
        respuesta.putObject("result").putArray("points").add(punto);
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenReturn(respuesta);

        assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.buscar(new float[]{1, 0}, 2, List.of()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "4294967296", "1.7"})
    void rechazaUnaPaginaQueNoPuedeIdentificarElOrigen(String pagina) throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("""
                        {"result":{"points":[{"id":1,"score":0.5,
                          "payload":{"doc_id":"documento-a","page":%s,"chunk_index":0,"text":"pasaje"}}]}}
                        """.formatted(pagina)));

        assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.buscar(new float[]{1, 0}, 2, List.of()));
    }

    @Test
    void rechazaIdentidadEnBlancoAunqueElCampoEstePresente() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("""
                        {"result":{"points":[{"id":" ","score":0.5,
                          "payload":{"doc_id":"documento-a","page":1,"chunk_index":0,"text":"pasaje"}}]}}
                        """));

        assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.buscar(new float[]{1, 0}, 2, List.of()));
    }

    @Test
    void recuperaDocumentosSinPaginaCuandoConservanUnaReferenciaDeOrigen() throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("""
                        {"result":{"points":[{"id":"punto","score":0.9,
                          "payload":{"doc_id":"fuente-aviso","page":null,"chunk_index":1,
                          "source_name":"https://example.invalid/aviso","text":"contenido"}}]}}
                        """));

        FragmentoRecuperado fragmento = cliente.buscar(new float[]{1, 0}, 1, List.of()).get(0);

        assertNull(fragmento.pagina());
        assertEquals("https://example.invalid/aviso", fragmento.nombreFuente());
        assertNull(fragmento.conPuntuacion(0.5).pagina());
        assertEquals(fragmento.nombreFuente(), fragmento.conPuntuacion(0.5).nombreFuente());
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"\"", "\" \""})
    void unaPaginaNulaRequiereReferenciaDeOrigen(String referencia) throws Exception {
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("""
                        {"result":{"points":[{"id":"punto","score":0.9,
                          "payload":{"doc_id":"fuente-aviso","page":null,"chunk_index":1,
                          "source_name":%s,"text":"contenido"}}]}}
                        """.formatted(referencia)));

        assertThrows(ExcepcionServicioExterno.class,
                () -> cliente.buscar(new float[]{1, 0}, 1, List.of()));
    }

    @Test
    void bm25SoloHabilitaLecturasCuandoLaCreacionDelIndiceTermina() throws Exception {
        var clienteLexico = clienteLexico();
        when(http.enviarPutJson(eq("http://qdrant:6333/collections/documentos"), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode())
                .thenThrow(new ExcepcionServicioExterno("Qdrant", "ya existe", 409));
        var sinIndice = (ObjectNode) coleccionConIndice(true);
        ((ObjectNode) sinIndice.at("/result/payload_schema")).removeAll();
        when(http.obtenerJson(URL_COLECCION, JsonNode.class))
                .thenReturn(sinIndice, sinIndice, coleccionConIndice(true));
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("{\"result\":{\"count\":0}}"));
        when(http.enviarPutJson(eq("http://qdrant:6333/collections/documentos/index?wait=true"),
                any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.readTree("{\"result\":{\"status\":\"acknowledged\"}}"))
                .thenReturn(conversorJson.readTree("{\"result\":{\"status\":\"completed\"}}"));

        assertThrows(ExcepcionServicioExterno.class, clienteLexico::inicializar);
        assertThrows(ExcepcionServicioExterno.class, () -> clienteLexico.buscarLexico("TLS", 6, List.of()));
        assertDoesNotThrow(clienteLexico::inicializar);
    }

    @Test
    void bm25RechazaUnaRespuestaDeColeccionSinEsquemaDePayload() throws Exception {
        var clienteLexico = clienteLexico();
        when(http.enviarPutJson(anyString(), any(), eq(JsonNode.class)))
                .thenReturn(conversorJson.createObjectNode());
        when(http.obtenerJson(URL_COLECCION, JsonNode.class))
                .thenReturn(configuracionColeccion(384, "Cosine"));

        assertThrows(ExcepcionServicioExterno.class, clienteLexico::inicializar);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.19.9", "0.99.1", "desconocida"})
    void rechazaVersionesSinBm25AntesDeModificarLaColeccion(String version) throws Exception {
        var clienteLexico = clienteLexico(version);
        var fallo = assertThrows(ExcepcionServicioExterno.class, clienteLexico::inicializar);
        assertTrue(fallo.getMessage().contains("1.20.0"));
        verify(http, never()).enviarPutJson(anyString(), any(), eq(JsonNode.class));
    }

    private ClienteQdrant clienteLexico() throws Exception {
        return clienteLexico("1.20.0");
    }

    private ClienteQdrant clienteLexico(String version) throws Exception {
        when(http.obtenerJson(URL_QDRANT + "/", JsonNode.class))
                .thenReturn(conversorJson.createObjectNode().put("version", version));
        return new ClienteQdrant(URL_QDRANT, "documentos", 384, "Cosine",
                0.2, true, 1.2, 0.75, 10, http);
    }

    private JsonNode coleccionConIndice(boolean conScoring) throws Exception {
        var info = (com.fasterxml.jackson.databind.node.ObjectNode) configuracionColeccion(384, "Cosine").path("result");
        info.putObject("payload_schema").set("text", conversorJson.readTree("""
                {"data_type":"text","points":3,"params":{
                  "type":"text","tokenizer":"word","lowercase":true,"ascii_folding":true,
                  "min_token_len":1,"stopwords":"spanish",
                  "stemmer":{"type":"snowball","language":"spanish"}}}
                """));
        if (conScoring) {
            ((com.fasterxml.jackson.databind.node.ObjectNode) info.at("/payload_schema/text/params"))
                    .putObject("scoring").put("type", "bm25");
        }
        return conversorJson.createObjectNode().set("result", info);
    }

    private FragmentoVectorizado fragmentoVectorizado(
            String idDocumento) {
        FragmentoDocumental fragmento = new FragmentoDocumental(
                idDocumento,
                "documento-a.pdf",
                2,
                4,
                10,
                30,
                "contenido");
        return new FragmentoVectorizado(
                fragmento,
                new float[] { 0.1f, 0.2f, 0.3f });
    }

    private JsonNode configuracionColeccion(
            int dimensiones,
            String distancia) throws Exception {
        return conversorJson.readTree("""
                {
                  "result": {
                    "config": {
                      "params": {
                        "vectors": {
                          "size": %d,
                          "distance": "%s"
                        }
                      }
                    }
                  }
                }
                """.formatted(dimensiones, distancia));
    }
}
