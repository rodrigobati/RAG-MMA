package com.rag.dominio;

public record CategoriaPeso(String nombre) {

    public CategoriaPeso {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre de la categoria de peso no puede estar vacio");
        }
        nombre = nombre.trim();
    }

    @Override
    public String toString() {
        return nombre;
    }
}
