package com.rag.error;

public class ExcepcionServicioExterno extends RuntimeException {
    private final String servicio;
    private final Integer estadoServicioExterno;

    public ExcepcionServicioExterno(String servicio, String mensaje) {
        super(mensaje);
        this.servicio = servicio;
        this.estadoServicioExterno = null;
    }

    public ExcepcionServicioExterno(String servicio, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.servicio = servicio;
        this.estadoServicioExterno = null;
    }

    public ExcepcionServicioExterno(String servicio, String mensaje, int estadoServicioExterno) {
        super(mensaje);
        this.servicio = servicio;
        this.estadoServicioExterno = estadoServicioExterno;
    }

    public String servicio() {
        return servicio;
    }

    public Integer estadoServicioExterno() {
        return estadoServicioExterno;
    }
}
