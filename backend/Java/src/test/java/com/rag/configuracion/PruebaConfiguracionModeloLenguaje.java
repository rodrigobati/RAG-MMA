package com.rag.configuracion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.infraestructura.gemini.ClienteGemini;
import com.rag.infraestructura.codex.ClienteCodex;
import com.rag.infraestructura.ollama.ClienteOllama;
import com.rag.infraestructura.openai.ClienteOpenAI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class PruebaConfiguracionModeloLenguaje {
    @Test
    void seleccionaCodexSinClavesDeApiDePago() {
        contexto.withPropertyValues("RAG_PROVEEDOR_LLM=codex", "RAG_CODEX_TOKEN=token-local-ficticio",
                        "OPENAI_API_KEY=", "GEMINI_API_KEY=")
                .run(resultado -> {
                    assertThat(resultado).hasSingleBean(ModeloLenguaje.class);
                    assertThat(resultado.getBean(ModeloLenguaje.class)).isInstanceOf(ClienteCodex.class);
                });
    }

    @Test
    void codexRequiereElTokenPrivadoLocal() {
        contexto.withPropertyValues("RAG_PROVEEDOR_LLM=codex", "RAG_CODEX_TOKEN=")
                .run(resultado -> assertThat(resultado.getStartupFailure())
                        .hasRootCauseMessage("Falta un RAG_CODEX_TOKEN local válido"));
    }

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(ConfiguracionPropiedades.class, ConfiguracionHttp.class,
                    ConfiguracionAdaptadores.class)
            .withBean(ObjectMapper.class, ObjectMapper::new);

    @Test
    void usaOllamaPorDefectoSinCredencialesDeOpenAI() {
        contexto.withPropertyValues("OPENAI_API_KEY=", "OPENAI_MODEL=", "GEMINI_API_KEY=", "GEMINI_MODEL=")
                .run(resultado -> {
                    assertThat(resultado).hasSingleBean(ModeloLenguaje.class);
                    assertThat(resultado.getBean(ModeloLenguaje.class)).isInstanceOf(ClienteOllama.class);
                });
    }

    @Test
    void seleccionaSoloOpenAICuandoSeConfigura() {
        contexto.withPropertyValues("RAG_PROVEEDOR_LLM=openai",
                        "OPENAI_MODEL=modelo-ficticio", "OPENAI_API_KEY=clave-ficticia")
                .run(resultado -> {
                    assertThat(resultado).hasSingleBean(ModeloLenguaje.class);
                    assertThat(resultado.getBean(ModeloLenguaje.class)).isInstanceOf(ClienteOpenAI.class);
                });
    }

    @Test
    void seleccionaSoloGeminiConSuClaveYModelo() {
        contexto.withPropertyValues("RAG_PROVEEDOR_LLM=gemini", "GEMINI_MODEL=modelo-ficticio",
                        "GEMINI_API_KEY=clave-ficticia.con-punto", "OPENAI_API_KEY=", "OPENAI_MODEL=")
                .run(resultado -> {
                    assertThat(resultado).hasSingleBean(ModeloLenguaje.class);
                    assertThat(resultado.getBean(ModeloLenguaje.class)).isInstanceOf(ClienteGemini.class);
                });
    }

    @ParameterizedTest
    @CsvSource({
            "OpenAI, OPENAI, '', modelo-ficticio, API_KEY",
            "OpenAI, OPENAI, clave-ficticia, '', MODEL",
            "Gemini, GEMINI, '', modelo-ficticio, API_KEY",
            "Gemini, GEMINI, clave-ficticia, '', MODEL"
    })
    void proveedorRemotoRequiereClaveYModelo(
            String nombre, String prefijo, String clave, String modelo, String campoFaltante) {
        contexto.withPropertyValues("RAG_PROVEEDOR_LLM=" + nombre,
                        prefijo + "_API_KEY=" + clave, prefijo + "_MODEL=" + modelo)
                .run(resultado -> assertThat(resultado.getStartupFailure())
                        .hasRootCauseMessage("Falta " + prefijo + "_" + campoFaltante + " para el proveedor " + nombre));
    }

    @Test
    void rechazaProveedorDesconocido() {
        contexto.withPropertyValues("RAG_PROVEEDOR_LLM=desconocido")
                .run(resultado -> assertThat(resultado.getStartupFailure()).isNotNull());
    }
}
