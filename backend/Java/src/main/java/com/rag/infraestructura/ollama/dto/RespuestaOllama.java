package com.rag.infraestructura.ollama.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RespuestaOllama(
        @JsonProperty("model") String modelo,
        @JsonProperty("response") String respuesta) {
}
