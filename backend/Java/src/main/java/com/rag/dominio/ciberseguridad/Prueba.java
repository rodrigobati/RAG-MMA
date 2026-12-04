package com.rag.dominio.ciberseguridad;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Procedimiento documentado que evalúa si sus requisitos se cumplen en un escenario. */
public class Prueba {

    private String nombreProcedimiento;
    private String idDocumento;
    private List<Condicion> condiciones;

    public Prueba(String nombreProcedimiento, String idDocumento, Collection<? extends Condicion> condiciones) {
        if (nombreProcedimiento == null || nombreProcedimiento.isBlank()) {
            throw new IllegalArgumentException("El nombre del procedimiento es obligatorio");
        }
        if (idDocumento == null || idDocumento.isBlank()) {
            throw new IllegalArgumentException("El documento fuente es obligatorio");
        }
        this.nombreProcedimiento = nombreProcedimiento;
        this.idDocumento = idDocumento;
        List<Condicion> copia = new ArrayList<>(condiciones);
        copia.sort(Comparator.comparing(Condicion::tipo));
        this.condiciones = List.copyOf(copia);
    }

    public String nombreProcedimiento() {
        return nombreProcedimiento;
    }

    public String idDocumento() {
        return idDocumento;
    }

    public ResultadoVerificacion evaluarPertinencia(Contexto contexto) {
        Objects.requireNonNull(contexto, "El contexto es obligatorio");
        if (condiciones.isEmpty()) {
            return ResultadoVerificacion.DESCONOCIDO;
        }

        boolean hayInformacionDesconocida = false;
        for (Condicion condicion : condiciones) {
            ResultadoVerificacion resultado = contexto.verificar(condicion);
            if (resultado == ResultadoVerificacion.NO_CUMPLE) {
                return ResultadoVerificacion.NO_CUMPLE;
            }
            if (resultado == ResultadoVerificacion.DESCONOCIDO) {
                hayInformacionDesconocida = true;
            }
        }
        return hayInformacionDesconocida
                ? ResultadoVerificacion.DESCONOCIDO : ResultadoVerificacion.CUMPLE;
    }
}
