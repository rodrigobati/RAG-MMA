package com.rag.dominio;

public record EstiloPelea(String nombre) {

    public EstiloPelea {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del estilo de pelea no puede estar vacio");
        }
        nombre = nombre.trim();
    }

    @Override
    public String toString() {
        return nombre;
    }
}
