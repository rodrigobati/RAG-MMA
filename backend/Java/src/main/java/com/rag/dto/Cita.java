package com.rag.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Cita(
        String id,
        String localizador,
        @JsonProperty("id_punto") String idPunto,
        @JsonProperty("id_documento") String idDocumento,
        @JsonProperty("nombre_fuente") String nombreFuente,
        Integer pagina,
        @JsonProperty("indice_fragmento") Integer indiceFragmento,
        @JsonProperty("caracter_inicio") Integer caracterInicio,
        @JsonProperty("caracter_fin") Integer caracterFin,
        double puntuacion,
        String texto) {
}
