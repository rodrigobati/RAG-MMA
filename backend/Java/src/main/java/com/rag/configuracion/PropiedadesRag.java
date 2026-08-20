package com.rag.configuracion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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
        @Valid @DefaultValue Vectores vectores,
        @Valid @DefaultValue Ollama ollama,
        @Valid @DefaultValue Http http,
        @Valid @DefaultValue Web web,
        @Valid @DefaultValue Ingesta ingesta) {

    public record Qdrant(
            @NotBlank
            @DefaultValue("http://localhost:6333")
            String url,
            @NotBlank
            @DefaultValue("docs_chunks")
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
