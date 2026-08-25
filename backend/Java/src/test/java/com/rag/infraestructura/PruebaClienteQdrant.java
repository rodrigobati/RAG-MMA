package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaClienteQdrant {

    @Mock
    private ClienteHttp http;

    private ClienteQdrant cliente;
    private final ObjectMapper conversorJson = new ObjectMapper();

    @BeforeEach
    void preparar() {
        cliente = new ClienteQdrant(
                "http://qdrant:6333",
                "fighters",
                384,
                "Cosine",
                0.2,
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
                "http://qdrant:6333/collections/fighters",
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

        cliente.guardar(List.of(fragmentoVectorizado("ilia-profile")));

        ArgumentCaptor<Object> captorCuerpo = ArgumentCaptor.forClass(Object.class);
        verify(http).enviarPutJson(
                eq("http://qdrant:6333/collections/fighters/points?wait=true"),
                captorCuerpo.capture(),
                eq(JsonNode.class));

        Map<String, Object> cuerpo = (Map<String, Object>) captorCuerpo.getValue();
        Map<String, Object> lote = (Map<String, Object>) cuerpo.get("batch");
        List<String> ids = (List<String>) lote.get("ids");
        String esperado = UUID.nameUUIDFromBytes(
                "ilia-profile:2:4".getBytes(StandardCharsets.UTF_8)).toString();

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

        cliente.eliminarPorIdDocumento("ilia");

        verify(http).enviarPostJson(
                eq("http://qdrant:6333/collections/fighters/points/delete?wait=true"),
                any(),
                eq(JsonNode.class));
    }

    @Test
    void exigeIdentificadorDocumentalParaGenerarIdEstable() {
        FragmentoDocumental sinId = new FragmentoDocumental(
                " ", "perfil.pdf", 2, 4, 10, 30, "contenido");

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
        resultado.putArray("result");
        when(http.enviarPostJson(anyString(), any(), eq(JsonNode.class))).thenReturn(resultado);

        cliente.buscar(new float[] { 1, 2 }, 2, List.of("ilia"));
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
                  "result": [
                    {
                      "id": "punto-1",
                      "score": 0.91,
                      "payload": {
                        "doc_id": "ilia",
                        "source_name": "ilia.pdf",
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
                        "doc_id": "volkanovski",
                        "source_name": "",
                        "page": 3,
                        "chunk_index": 1,
                        "char_start": null,
                        "char_end": "desconocido",
                        "text": "otro contenido"
                      }
                    }
                  ]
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
        assertEquals("ilia.pdf", fragmentos.get(0).nombreFuente());
        assertEquals(10, fragmentos.get(0).caracterInicio());
        assertEquals("volkanovski", fragmentos.get(1).nombreFuente());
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

    private FragmentoVectorizado fragmentoVectorizado(
            String idDocumento) {
        FragmentoDocumental fragmento = new FragmentoDocumental(
                idDocumento,
                "ilia.pdf",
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
