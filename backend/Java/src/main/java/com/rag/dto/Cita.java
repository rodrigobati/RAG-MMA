package com.rag.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.rag.aplicacion.modelo.TipoPuntuacion;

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
        @JsonProperty("tipo_puntuacion") TipoPuntuacion tipoPuntuacion,
        String texto) {

    public Cita(String id, String localizador, String idPunto, String idDocumento,
            String nombreFuente, Integer pagina, Integer indiceFragmento,
            Integer caracterInicio, Integer caracterFin, double puntuacion, String texto) {
        this(id, localizador, idPunto, idDocumento, nombreFuente, pagina, indiceFragmento,
                caracterInicio, caracterFin, puntuacion, TipoPuntuacion.SIMILITUD_COSENO, texto);
    }
}
