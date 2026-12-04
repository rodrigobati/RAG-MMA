package com.rag.dominio.ciberseguridad;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;

import org.junit.jupiter.api.Assertions;

class PruebaSoftware {

    @Test
    void reconoceLaMismaIdentidadEnInstanciasDistintas() {
        Software registrado = new Software("Apache Software Foundation", "Apache HTTP Server");
        Software requerido = new Software("Apache Software Foundation", "Apache HTTP Server");

        Assertions.assertNotSame(registrado, requerido);
        Assertions.assertTrue(registrado.equals(registrado));
        Assertions.assertFalse(registrado.equals(null));
        Assertions.assertFalse(registrado.equals("Apache HTTP Server"));
        Assertions.assertEquals(registrado, requerido);
        Assertions.assertEquals(requerido, registrado);
        Assertions.assertEquals(registrado.hashCode(), requerido.hashCode());
        Assertions.assertEquals(1, new HashSet<>(java.util.List.of(registrado, requerido)).size());
        Assertions.assertEquals("Apache Software Foundation", registrado.proveedor());
        Assertions.assertEquals("Apache HTTP Server", registrado.nombre());
    }

    @Test
    void compartirUnSoloDatoNoDefineLaIgualdad() {
        Software apache = new Software("Apache Software Foundation", "Apache HTTP Server");
        Assertions.assertNotEquals(apache, new Software("Otro proyecto", "Apache HTTP Server"));
        Assertions.assertNotEquals(apache, new Software("Apache Software Foundation", "Otro Software"));
    }

    @Test
    void conservaLosValoresSinInventarNormalizacionesOAlias() {
        Software literal = new Software(" Apache ", "HTTP Server");
        Assertions.assertEquals(" Apache ", literal.proveedor());
        Assertions.assertNotEquals(literal, new Software("Apache", "HTTP Server"));
        Assertions.assertNotEquals(literal, new Software(" Apache ", "http server"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rechazaIdentidadesIncompletas(String valor) {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Software(valor, "Servidor"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Software("Proyecto", valor));
    }
}
