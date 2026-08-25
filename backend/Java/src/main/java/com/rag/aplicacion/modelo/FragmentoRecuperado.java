package com.rag.aplicacion.modelo;

public record FragmentoRecuperado(
        String idPunto,
        String idDocumento,
        String nombreFuente,
        int pagina,
        int indiceFragmento,
        Integer caracterInicio,
        Integer caracterFin,
        double puntuacion,
        String texto) {
}
