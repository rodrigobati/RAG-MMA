package com.rag.aplicacion.modelo;

public record FragmentoRecuperado(
        String idPunto,
        String idDocumento,
        String nombreFuente,
        Integer pagina,
        int indiceFragmento,
        Integer caracterInicio,
        Integer caracterFin,
        double puntuacion,
        String texto) {

    public FragmentoRecuperado conPuntuacion(double nuevaPuntuacion) {
        return new FragmentoRecuperado(idPunto, idDocumento, nombreFuente, pagina,
                indiceFragmento, caracterInicio, caracterFin, nuevaPuntuacion, texto);
    }
}
