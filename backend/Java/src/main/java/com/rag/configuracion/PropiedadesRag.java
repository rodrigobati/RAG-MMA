package com.rag.configuracion;

import com.rag.aplicacion.modelo.ModoRecuperacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "rag")
public record PropiedadesRag(
        @Valid @DefaultValue Qdrant qdrant,
        @Valid @DefaultValue Recuperacion recuperacion,
        @Valid @DefaultValue Vectores vectores,
        @Valid @DefaultValue Ollama ollama,
        @NotNull @DefaultValue("OLLAMA") ProveedorLlm proveedorLlm,
        @DefaultValue("") String modeloOpenai,
        @DefaultValue("") String modeloGemini,
        @Valid @DefaultValue Http http,
        @Valid @DefaultValue Web web,
        @Valid @DefaultValue Ingesta ingesta) {

    public enum ProveedorLlm {
        OLLAMA,
        OPENAI,
        GEMINI,
        CODEX
    }

    public record Qdrant(
            @NotBlank
            @DefaultValue("http://localhost:6333")
            String url,
            @NotBlank
            @DefaultValue("docs_ciberseguridad")
            String coleccion,
            @Positive
            @DefaultValue("384")
            int dimensiones,
            @NotBlank
            @DefaultValue("Cosine")
            String distancia,
            @DecimalMin("0.0")
            @DecimalMax("1.0")
            @DefaultValue("0.2")
            double umbralPuntuacion) {
    }

    public record Vectores(
            @NotBlank
            @DefaultValue("http://localhost:9000/generar-vectores")
            String url) {
    }

    public record Recuperacion(
            @NotNull @DefaultValue("VECTORIAL") ModoRecuperacion modo,
            @Min(15) @Max(200) @DefaultValue("30") int limiteVectorial,
            @Min(15) @Max(200) @DefaultValue("30") int limiteLexico,
            @Positive @DefaultValue("60") int constanteRrf,
            @DecimalMin("0.0") @DecimalMax("3.4028234663852886E38")
            @DefaultValue("1.2") double saturacionBm25,
            @DecimalMin("0.0") @DecimalMax("1.0")
            @DefaultValue("0.75") double normalizacionBm25,
            @Min(1) @Max(120) @DefaultValue("10") int tiempoQdrantSegundos) {
    }

    public record Ollama(
            @NotBlank
            @DefaultValue("http://localhost:11434/api/generate")
            String url,
            @NotBlank
            @DefaultValue("llama3.1:8b-instruct-q4_K_M")
            String modelo) {
    }

    public record Http(
            @NotNull
            @DefaultValue("30s")
            Duration tiempoConexion,
            @NotNull
            @DefaultValue("120s")
            Duration tiempoLectura,
            @NotNull
            @DefaultValue("30s")
            Duration tiempoEscritura) {
    }

    public record Web(
            @NotEmpty
            @DefaultValue("http://localhost:5173")
            List<@NotBlank String> origenesPermitidos) {
    }

    public record Ingesta(
            @Positive
            @DefaultValue("8")
            int tamanioLote,
            @Positive
            @DefaultValue("600")
            int tamanioFragmento,
            @PositiveOrZero
            @DefaultValue("50")
            int solapamiento) {
    }
}
