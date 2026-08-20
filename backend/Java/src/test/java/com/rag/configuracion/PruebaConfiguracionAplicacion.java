package com.rag.configuracion;

import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.repositorio.RepositorioLuchadores;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude="
                + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration",
        "rag.qdrant.url=http://qdrant-prueba:6333",
        "rag.qdrant.coleccion=coleccion-prueba",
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

    @MockBean
    private RepositorioLuchadores repositorioLuchadores;

    @Autowired
    private PropiedadesRag propiedades;

    @Autowired
    private OkHttpClient clienteHttp;

    @Autowired
    private ParametrosIngesta parametrosIngesta;

    @Autowired
    private MockMvc simuladorMvc;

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
