package com.rag.dominio.ciberseguridad;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.module.ModuleDescriptor;
import java.util.Comparator;

import org.junit.jupiter.api.Assertions;

class PruebaRequisitos {

    private Comparator<String> orden = Comparator.comparing(ModuleDescriptor.Version::parse);

    @Test
    void exigeLaVersionExactaSinNormalizarla() {
        RequisitoVersion requisito = new RequisitoVersion("2.4.1");
        Assertions.assertTrue(requisito.cumple("2.4.1"));
        Assertions.assertFalse(requisito.cumple("2.4.2"));
        Assertions.assertFalse(requisito.cumple("2.4.01"));
    }

    @ParameterizedTest
    @CsvSource({
            "2.3.9,true,true,false",
            "2.4.0,true,true,true",
            "2.4.0,true,false,true",
            "2.4.0,false,true,false",
            "2.4.0,false,false,false",
            "2.4.1,true,true,true",
            "2.4.1,false,false,true",
            "2.4.3,true,true,true",
            "2.4.3,false,true,true",
            "2.4.3,true,false,false",
            "2.4.3,false,false,false",
            "2.4.4,true,true,false"
    })
    void respetaLosLimitesInclusivosYExclusivos(
            String version, boolean incluirInferior, boolean incluirSuperior, boolean esperado) {
        RequisitoVersion rango = new RequisitoVersion(
                "2.4.0", incluirInferior, "2.4.3", incluirSuperior, orden);
        Assertions.assertEquals(esperado, rango.cumple(version));
    }

    @Test
    void utilizaElOrdenRecibidoEnLugarDeSuponerUnOrdenLexicografico() {
        RequisitoVersion rango = new RequisitoVersion("2.9.0", true, "2.10.0", true, orden);
        Assertions.assertTrue(rango.cumple("2.10.0"));
        Assertions.assertFalse(rango.cumple("2.8.9"));
    }

    @Test
    void permiteUnRangoDeUnSoloValorCuandoAmbosLimitesEstanIncluidos() {
        RequisitoVersion rango = new RequisitoVersion("2.4.1", true, "2.4.1", true, orden);
        Assertions.assertTrue(rango.cumple("2.4.1"));
        Assertions.assertFalse(rango.cumple("2.4.2"));
    }

    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false"})
    void rechazaRangosVacios(boolean incluirInferior, boolean incluirSuperior) {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new RequisitoVersion("2.4.1", incluirInferior, "2.4.1", incluirSuperior, orden));
    }

    @Test
    void rechazaUnOrdenDeLimitesInvertidoYLaAusenciaDeComparador() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new RequisitoVersion("2.4.3", true, "2.4.0", true, orden));
        Assertions.assertThrows(NullPointerException.class,
                () -> new RequisitoVersion("2.4.0", true, "2.4.3", true, null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void exigeVersionesConocidasYLimitesValidos(String valor) {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new RequisitoVersion(valor));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new RequisitoVersion("2.4.1").cumple(valor));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new RequisitoVersion(valor, true, "2.4.3", true, orden));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new RequisitoVersion("2.4.0", true, valor, true, orden));
    }

    @Test
    void comparaValoresDeConfiguracionLiteralesIncluyendoFalsoYCadenaVacia() {
        RequisitoConfiguracion habilitado = new RequisitoConfiguracion("modulo", "habilitado");
        Assertions.assertTrue(habilitado.cumple("habilitado"));
        Assertions.assertFalse(habilitado.cumple("deshabilitado"));
        Assertions.assertTrue(new RequisitoConfiguracion("opcion", "false").cumple("false"));
        Assertions.assertTrue(new RequisitoConfiguracion("opcion", "").cumple(""));
        Assertions.assertEquals("modulo", habilitado.opcion());
        Assertions.assertEquals("habilitado", habilitado.valorEsperado());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void exigeUnaOpcionDeConfiguracionIdentificable(String opcion) {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new RequisitoConfiguracion(opcion, "valor"));
    }

    @Test
    void unValorNuloNoRepresentaUnaConfiguracionConocida() {
        Assertions.assertThrows(NullPointerException.class, () -> new RequisitoConfiguracion("opcion", null));
        Assertions.assertThrows(NullPointerException.class, () -> new RequisitoConfiguracion("opcion", "valor").cumple(null));
    }
}
