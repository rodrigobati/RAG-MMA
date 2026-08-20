package com.rag.dominio;

public record Guardia(String nombre) {

    public Guardia {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre de la guardia no puede estar vacio");
        }
        nombre = nombre.trim();
    }

    @Override
    public String toString() {
        return nombre;
    }
}
