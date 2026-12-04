package com.rag.dominio.ciberseguridad;

import org.junit.jupiter.api.Test;

import java.lang.module.ModuleDescriptor;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Assertions;

class PruebaContexto {

    private Software apache = new Software("Apache Software Foundation", "Apache HTTP Server");

    @Test
    void distinguePresenciaAusenciaEInformacionDesconocidaUsandoLaIdentidadDelSoftware() {
        Software otraInstancia = new Software(apache.proveedor(), apache.nombre());
        Contexto presente = new Contexto(Map.of(apache, true), Map.of(), Map.of());
        Contexto ausente = new Contexto(Map.of(apache, false), Map.of(), Map.of());
        Contexto desconocido = new Contexto(Map.of(new Software("Otro", "Servidor"), true), Map.of(), Map.of());

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, presente.verificarPresencia(otraInstancia));
        Assertions.assertEquals(ResultadoVerificacion.NO_CUMPLE, ausente.verificarPresencia(otraInstancia));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, desconocido.verificarPresencia(otraInstancia));
    }

    @Test
    void verificaVersionExactaYRangoYConservaLaAusenciaDeDatos() {
        Contexto contexto = new Contexto(Map.of(), Map.of(apache, "2.4.1"), Map.of());
        Contexto desconocido = new Contexto(Map.of(), Map.of(), Map.of());
        RequisitoVersion rango = new RequisitoVersion("2.4.0", true, "2.4.3", false,
                Comparator.comparing(ModuleDescriptor.Version::parse));

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarVersion(apache, new RequisitoVersion("2.4.1")));
        Assertions.assertEquals(ResultadoVerificacion.NO_CUMPLE, contexto.verificarVersion(apache, new RequisitoVersion("2.4.2")));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarVersion(apache, rango));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, desconocido.verificarVersion(apache, rango));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, desconocido.verificarVersion(apache, new RequisitoVersion("2.4.1")));
    }

    @Test
    void elMismoSoftwarePuedeTenerVersionesDistintasEnDosContextos() {
        Software requerido = new Software(apache.proveedor(), apache.nombre());
        Contexto primero = new Contexto(Map.of(apache, true), Map.of(apache, "2.4.1"), Map.of());
        Contexto segundo = new Contexto(Map.of(requerido, true), Map.of(requerido, "2.4.2"), Map.of());
        RequisitoVersion requisito = new RequisitoVersion("2.4.1");

        Assertions.assertEquals(apache, requerido);
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, primero.verificarPresencia(requerido));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, segundo.verificarPresencia(apache));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, primero.verificarVersion(requerido, requisito));
        Assertions.assertEquals(ResultadoVerificacion.NO_CUMPLE, segundo.verificarVersion(apache, requisito));
    }

    @Test
    void distingueConfiguracionCoincidenteDiferenteYDesconocida() {
        Contexto contexto = new Contexto(Map.of(), Map.of(),
                Map.of(apache, Map.of("modulo", "habilitado", "vacia", "", "booleana", "false")));

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarConfiguracion(apache,
                new RequisitoConfiguracion("modulo", "habilitado")));
        Assertions.assertEquals(ResultadoVerificacion.NO_CUMPLE, contexto.verificarConfiguracion(apache,
                new RequisitoConfiguracion("modulo", "deshabilitado")));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, contexto.verificarConfiguracion(apache,
                new RequisitoConfiguracion("otra", "habilitado")));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, new Contexto(Map.of(), Map.of(), Map.of())
                .verificarConfiguracion(apache, new RequisitoConfiguracion("modulo", "habilitado")));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarConfiguracion(apache, new RequisitoConfiguracion("vacia", "")));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarConfiguracion(apache, new RequisitoConfiguracion("booleana", "false")));
    }

    @Test
    void protegeLaInstantaneaFrenteACambiosEnLosMapasOriginales() {
        Map<Software, Boolean> presencias = new HashMap<>(Map.of(apache, true));
        Map<Software, String> versiones = new HashMap<>(Map.of(apache, "2.4.1"));
        Map<String, String> opciones = new HashMap<>(Map.of("modulo", "habilitado"));
        Map<Software, Map<String, String>> configuraciones = new HashMap<>(Map.of(apache, opciones));
        Contexto contexto = new Contexto(presencias, versiones, configuraciones);

        presencias.put(apache, false);
        versiones.clear();
        opciones.put("modulo", "deshabilitado");
        configuraciones.clear();

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarPresencia(apache));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarVersion(apache, new RequisitoVersion("2.4.1")));
        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, contexto.verificarConfiguracion(apache,
                new RequisitoConfiguracion("modulo", "habilitado")));
    }

    @Test
    void rechazaDatosConocidosInvalidosEnLugarDeConfundirlosConDesconocimiento() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new Contexto(Map.of(), Map.of(apache, " "), Map.of()));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new Contexto(Map.of(), Map.of(), Map.of(apache, Map.of(" ", "valor"))));
        Map<Software, Boolean> presenciaNula = new HashMap<>();
        presenciaNula.put(apache, null);
        Assertions.assertThrows(NullPointerException.class, () -> new Contexto(presenciaNula, Map.of(), Map.of()));
        Assertions.assertThrows(NullPointerException.class, () -> new Contexto(null, Map.of(), Map.of()));
        Assertions.assertThrows(NullPointerException.class, () -> new Contexto(Map.of(), null, Map.of()));
        Assertions.assertThrows(NullPointerException.class, () -> new Contexto(Map.of(), Map.of(), null));
    }

    @Test
    void requiereSoftwareYRequisitosAlConsultar() {
        Contexto contexto = new Contexto(Map.of(), Map.of(), Map.of());
        Assertions.assertThrows(NullPointerException.class, () -> contexto.verificarPresencia(null));
        Assertions.assertThrows(NullPointerException.class, () -> contexto.verificarVersion(null, new RequisitoVersion("1")));
        Assertions.assertThrows(NullPointerException.class, () -> contexto.verificarVersion(apache, null));
        Assertions.assertThrows(NullPointerException.class,
                () -> contexto.verificarConfiguracion(null, new RequisitoConfiguracion("modulo", "habilitado")));
        Assertions.assertThrows(NullPointerException.class, () -> contexto.verificarConfiguracion(apache, null));
        Assertions.assertThrows(NullPointerException.class, () -> contexto.verificar(null));
    }
}
