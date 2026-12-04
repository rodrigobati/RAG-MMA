package com.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SolicitudIncorporacionCve(
        @NotBlank @Pattern(regexp = "CVE-[0-9]{4}-[0-9]{4,}") String identificador) {
}
