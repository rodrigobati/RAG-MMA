package com.rag.aplicacion.modelo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PruebaFragmentoVectorizado {

    @Test
    void protegeElVectorRecibidoYElVectorDevuelto() {
        float[] original = new float[] { 0.1f, 0.2f };
        FragmentoVectorizado fragmento = new FragmentoVectorizado(
                fragmentoDocumental(),
                original);

        original[0] = 9f;
        float[] obtenido = fragmento.vector();
        obtenido[1] = 8f;

        assertArrayEquals(
                new float[] { 0.1f, 0.2f },
                fragmento.vector());
    }

    @Test
    void rechazaComponentesNulos() {
        assertThrows(
                NullPointerException.class,
                () -> new FragmentoVectorizado(
                        null,
                        new float[] { 0.1f }));
        assertThrows(
                NullPointerException.class,
                () -> new FragmentoVectorizado(
                        fragmentoDocumental(),
                        null));
    }

    private FragmentoDocumental fragmentoDocumental() {
        return new FragmentoDocumental(
                "aviso-servidor",
                "aviso-servidor.pdf",
                1,
                1,
                0,
                20,
                "contenido");
    }
}
