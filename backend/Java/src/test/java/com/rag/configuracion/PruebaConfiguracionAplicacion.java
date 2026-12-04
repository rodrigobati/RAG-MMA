package com.rag.configuracion;

import com.rag.aplicacion.modelo.ParametrosIngesta;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "rag.qdrant.url=http://qdrant-prueba:6333",
        "rag.qdrant.coleccion=coleccion-prueba",
        "rag.catalogo.url=jdbc:h2:mem:configuracion-cve;DB_CLOSE_DELAY=-1",
        "rag.http.tiempo-conexion=2s",
        "rag.http.tiempo-lectura=3s",
        "rag.http.tiempo-escritura=4s",
        "rag.web.origenes-permitidos=https://interfaz.prueba",
        "rag.ingesta.tamanio-lote=4",
        "rag.ingesta.tamanio-fragmento=300",
        "rag.ingesta.solapamiento=25"
})
@AutoConfigureMockMvc
class PruebaConfiguracionAplicacion {

    @Autowired
    private PropiedadesRag propiedades;

    @Autowired
    private OkHttpClient clienteHttp;

    @Autowired
    private ParametrosIngesta parametrosIngesta;

    @Autowired
    private MockMvc simuladorMvc;
    @Autowired
    private com.rag.aplicacion.puerto.CatalogoCve catalogo;

    @Test
    void conectaElCatalogoSqlConLaClasificacionYElEndpointRealDeSpring() throws Exception {
        catalogo.guardar(new com.rag.aplicacion.modelo.FichaCve("doc-configuracion", "https://example.invalid",
                new com.rag.aplicacion.modelo.DatosCve("CVE-2050-12345",
                        java.time.LocalDateTime.parse("2050-02-01T00:00:00"), null)));
        simuladorMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/consultar")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"CVE publicadas desde 2050\"}"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.tipoConsulta").value("ESTRUCTURADA"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.respuesta").value(org.hamcrest.Matchers.containsString("CVE-2050-12345")));
    }

    @Test
    void enlazaPropiedadesYConstruyeLosComponentesConfigurados() {
        assertEquals(
                "http://qdrant-prueba:6333",
                propiedades.qdrant().url());
        assertEquals(
                "coleccion-prueba",
                propiedades.qdrant().coleccion());
        assertEquals(2000, clienteHttp.connectTimeoutMillis());
        assertEquals(3000, clienteHttp.readTimeoutMillis());
        assertEquals(4000, clienteHttp.writeTimeoutMillis());
        assertEquals(new ParametrosIngesta(4, 300, 25), parametrosIngesta);
    }

    @Test
    void aplicaCorsGlobalDesdeLasPropiedades() throws Exception {
        simuladorMvc.perform(options("/informacion")
                        .header("Origin", "https://interfaz.prueba")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "https://interfaz.prueba"));
    }
}
