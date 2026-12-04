package com.rag.dominio.ciberseguridad;

import java.util.Objects;

/** Identidad de catálogo; conserva los nombres recibidos sin normalizar ni resolver alias. */
public class Software {

    private String proveedor;
    private String nombre;

    public Software(String proveedor, String nombre) {
        if (proveedor == null || proveedor.isBlank()) {
            throw new IllegalArgumentException("El proveedor del Software es obligatorio");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del Software es obligatorio");
        }
        this.proveedor = proveedor;
        this.nombre = nombre;
    }

    public String proveedor() {
        return proveedor;
    }

    public String nombre() {
        return nombre;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (otro == null || getClass() != otro.getClass()) {
            return false;
        }
        Software software = (Software) otro;
        return proveedor.equals(software.proveedor) && nombre.equals(software.nombre);
    }

    @Override
    public int hashCode() {
        return Objects.hash(proveedor, nombre);
    }
}
