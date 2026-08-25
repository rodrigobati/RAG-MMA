package com.rag.aplicacion.modelo;

import java.util.Objects;

public record FragmentoVectorizado(
        FragmentoDocumental fragmento,
        float[] vector) {

    public FragmentoVectorizado {
        Objects.requireNonNull(fragmento, "fragmento no puede ser nulo");
        Objects.requireNonNull(vector, "vector no puede ser nulo");
        vector = vector.clone();
    }

    @Override
    public float[] vector() {
        return vector.clone();
    }
}
