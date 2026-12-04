package com.rag.configuracion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.infraestructura.ClienteHttp;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PruebaConfiguracionFuente {

    @Test
    void suministraLaFuenteConLaUrlConfiguradaSinConsultarDuranteElArranque() throws Exception {
        ClienteHttp clienteHttp = mock(ClienteHttp.class);
        ObjectMapper conversorJson = new ObjectMapper();
        ApplicationContextRunner contexto = new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(ConfiguracionPropiedades.class, ConfiguracionAdaptadores.class)
                .withBean(ObjectMapper.class, () -> conversorJson)
                .withBean(OkHttpClient.class, () -> mock(OkHttpClient.class))
                .withBean(ClienteHttp.class, () -> clienteHttp)
                .withPropertyValues("rag.fuentes.nvd.url=https://example.invalid/nvd",
                        "RAG_PROVEEDOR_LLM=ollama");

        contexto.run(resultado -> {
            assertThat(resultado).hasSingleBean(Fuente.class);
            verifyNoInteractions(clienteHttp);
            when(clienteHttp.obtenerJson(
                    "https://example.invalid/nvd?cveIds=CVE-2026-12345", JsonNode.class))
                    .thenReturn(conversorJson.readTree("{\"totalResults\":0,\"vulnerabilities\":[]}"));

            assertThat(resultado.getBean(Fuente.class).obtenerDocumento("CVE-2026-12345")).isEmpty();
        });
    }
}
