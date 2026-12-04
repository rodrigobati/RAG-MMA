package com.rag.dominio.ciberseguridad;

import java.util.Objects;

/** Comprobación literal de una opción conocida; un valor vacío también es información. */
public class RequisitoConfiguracion {

    private String opcion;
    private String valorEsperado;

    public RequisitoConfiguracion(String opcion, String valorEsperado) {
        if (opcion == null || opcion.isBlank()) {
            throw new IllegalArgumentException("La opción de configuración es obligatoria");
        }
        this.opcion = opcion;
        this.valorEsperado = Objects.requireNonNull(valorEsperado, "El valor esperado es obligatorio");
    }

    public String opcion() {
        return opcion;
    }

    public String valorEsperado() {
        return valorEsperado;
    }

    public boolean cumple(String valor) {
        return valorEsperado.equals(Objects.requireNonNull(valor, "El valor debe ser conocido"));
    }
}
