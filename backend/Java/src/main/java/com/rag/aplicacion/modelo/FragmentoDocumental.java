package com.rag.aplicacion.modelo;

public record FragmentoDocumental(
        String idDocumento,
        String nombreFuente,
        Integer pagina,
        int indiceFragmento,
        int caracterInicio,
        int caracterFin,
        String texto) {
}
