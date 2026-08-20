package com.rag.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitudConsulta(
        @NotBlank(message = "la pregunta no puede estar vacia")
        @Size(
                max = 1000,
                message = "la pregunta no puede superar los 1000 caracteres")
        String pregunta,
        @Min(value = 1, message = "k debe ser mayor o igual a 1")
        @Max(value = 15, message = "k no puede ser mayor a 15")
        Integer k) {
}
