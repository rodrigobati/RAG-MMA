package com.rag.infraestructura.ollama.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SolicitudOllama(
        @JsonProperty("model") String modelo,
        @JsonProperty("prompt") String instruccion,
        @JsonProperty("stream") boolean transmitir) {
}
