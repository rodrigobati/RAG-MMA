package com.rag.aplicacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dto.RespuestaConsulta;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ClienteQdrant;
import com.rag.infraestructura.nvd.FuenteNvd;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Recorre adaptadores y casos de uso reales, sustituyendo solo transporte, vectores y LLM. */
@ExtendWith(MockitoExtension.class)
class PruebaIncorporacionDocumental {

    @Mock
    private ClienteHttp http;
    @Mock
    private GeneradorVectores vectores;
    @Mock
    private ModeloLenguaje lenguaje;

    @Test
    void incorporaUnRegistroDesdeFuenteYLoRecuperaConSuReferenciaSinInventarPaginas() throws Exception {
        ObjectMapper json = new ObjectMapper();
        JsonNode registro;
        try (var entrada = getClass().getResourceAsStream("/nvd/registro-sintetico.json")) {
            registro = json.readTree(entrada);
        }
        String referencia = "https://nvd.nist.gov/vuln/detail/CVE-2026-12345";
        String coleccion = "https://qdrant.invalid/collections/prueba";
        when(http.obtenerJson("https://nvd.invalid/cves?cveIds=CVE-2026-12345", JsonNode.class))
                .thenReturn(registro);
        when(http.enviarPostJson(eq(coleccion + "/points/delete?wait=true"), any(), eq(JsonNode.class)))
                .thenReturn(json.createObjectNode());
        List<JsonNode> puntosGuardados = new ArrayList<>();
        when(http.enviarPutJson(eq(coleccion + "/points?wait=true"), any(), eq(JsonNode.class)))
                .thenAnswer(invocacion -> {
                    JsonNode lote = json.valueToTree(invocacion.getArgument(1));
                    JsonNode ids = lote.at("/batch/ids");
                    JsonNode payloads = lote.at("/batch/payloads");
                    for (int indice = 0; indice < ids.size(); indice++) {
                        var punto = json.createObjectNode();
                        punto.set("id", ids.get(indice));
                        punto.put("score", 0.9);
                        punto.set("payload", payloads.get(indice));
                        puntosGuardados.add(punto);
                    }
                    return json.createObjectNode();
                });
        when(vectores.generarVectores(anyList())).thenAnswer(invocacion -> {
            List<String> textos = invocacion.getArgument(0);
            return textos.stream().map(texto -> new float[]{1, 0}).toList();
        });
        ClienteQdrant almacen = new ClienteQdrant("https://qdrant.invalid", "prueba", 2,
                "Cosine", 0.2, false, 1.2, 0.75, 10, http);
        Fuente fuente = new FuenteNvd(http, "https://nvd.invalid/cves");
        ServicioIngesta ingesta = new ServicioIngesta(vectores, almacen, new ParametrosIngesta(2, 250, 25), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));

        String idDocumento = new ServicioIncorporacionDocumentos(fuente, ingesta)
                .incorporar("CVE-2026-12345").orElseThrow();

        assertTrue(puntosGuardados.size() > 2);
        for (JsonNode punto : puntosGuardados) {
            assertEquals(idDocumento, punto.at("/payload/doc_id").asText());
            assertEquals(referencia, punto.at("/payload/source_name").asText());
            assertTrue(punto.at("/payload/page").isNull());
            assertTrue(punto.at("/payload/chunk_index").asInt() >= 1);
        }

        when(http.enviarPostJson(eq(coleccion + "/points/query?timeout=10"), any(), eq(JsonNode.class)))
                .thenAnswer(invocacion -> {
                    JsonNode consulta = json.valueToTree(invocacion.getArgument(1));
                    assertEquals(idDocumento, consulta.at("/filter/must/0/match/any/0").asText());
                    var respuesta = json.createObjectNode();
                    var puntos = respuesta.putObject("result").putArray("points");
                    puntosGuardados.forEach(puntos::add);
                    return respuesta;
                });
        when(vectores.generarVector(anyString())).thenReturn(new float[]{1, 0});
        when(lenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada("El documento contiene el registro solicitado [C1]."));
        ServicioRecuperacionDocumental recuperacion = new ServicioRecuperacionDocumental(vectores, almacen,
                ModoRecuperacion.VECTORIAL, TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60);
        ServicioConsultaDocumental consulta = new ServicioConsultaDocumental(
                recuperacion, lenguaje, new ValidadorRespuestaDocumental());

        RespuestaConsulta respuesta = consulta.consultar("¿Qué describe el registro?", 18,
                AlcanceDocumental.soloDocumentos(List.of(idDocumento)));

        JsonNode respuestaJson = json.valueToTree(respuesta);
        assertEquals(1, respuesta.citas().size());
        assertEquals(referencia, respuestaJson.at("/citas/0/nombre_fuente").asText());
        assertTrue(respuestaJson.at("/citas/0/pagina").isNull());
        assertEquals(idDocumento + ":f1", respuesta.citas().get(0).localizador());
        assertEquals(puntosGuardados.get(0).at("/payload/text").asText(), respuesta.citas().get(0).texto());
        ArgumentCaptor<String> instruccion = ArgumentCaptor.forClass(String.class);
        verify(lenguaje).generarRespuesta(instruccion.capture());
        assertTrue(instruccion.getValue().contains(referencia));
        assertFalse(instruccion.getValue().contains("Página:"));
    }
}
