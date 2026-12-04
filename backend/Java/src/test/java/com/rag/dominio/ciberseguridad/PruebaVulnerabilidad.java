package com.rag.dominio.ciberseguridad;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assertions;

class PruebaVulnerabilidad {

    private Software apache = new Software("Apache Software Foundation", "Apache HTTP Server");
    private Contexto vacio = new Contexto(Map.of(), Map.of(), Map.of());

    @Test
    void todasLasCondicionesDocumentadasDebenCumplirseParaQueAplique() {
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(
                new CondicionConfiguracion(apache, new RequisitoConfiguracion("modulo", "habilitado")),
                new CondicionVersion(apache, new RequisitoVersion("2.4.1")),
                new CondicionPresencia(apache)));
        Contexto contexto = new Contexto(Map.of(apache, true), Map.of(apache, "2.4.1"),
                Map.of(apache, Map.of("modulo", "habilitado")));

        Assertions.assertEquals(Aplicabilidad.APLICA, vulnerabilidad.evaluarAplicabilidad(contexto));
    }

    @Test
    void unaCondicionIncumplidaPrevaleceSobreLaInformacionDesconocida() {
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(
                new CondicionVersion(apache, new RequisitoVersion("2.4.1")),
                new CondicionConfiguracion(apache, new RequisitoConfiguracion("modulo", "habilitado"))));
        Contexto contexto = new Contexto(Map.of(), Map.of(), Map.of(apache, Map.of("modulo", "deshabilitado")));

        Assertions.assertEquals(Aplicabilidad.NO_APLICA, vulnerabilidad.evaluarAplicabilidad(contexto));
    }

    @Test
    void sinCondicionesOConInformacionFaltanteLaAplicabilidadEsIndeterminada() {
        Assertions.assertEquals(Aplicabilidad.INDETERMINADA, new Vulnerabilidad(List.of()).evaluarAplicabilidad(vacio));
        Assertions.assertEquals(Aplicabilidad.INDETERMINADA,
                new Vulnerabilidad(List.of(new CondicionPresencia(apache))).evaluarAplicabilidad(vacio));
        Assertions.assertEquals(Aplicabilidad.NO_APLICA, new Vulnerabilidad(List.of(new CondicionPresencia(apache)))
                .evaluarAplicabilidad(new Contexto(Map.of(apache, false), Map.of(), Map.of())));
    }

    @Test
    void noExigeConfiguracionNiVersionCuandoLaVulnerabilidadNoLasDeclara() {
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(new CondicionPresencia(apache)));
        Contexto contexto = new Contexto(Map.of(apache, true), Map.of(), Map.of());
        Assertions.assertEquals(Aplicabilidad.APLICA, vulnerabilidad.evaluarAplicabilidad(contexto));
    }

    @ParameterizedTest
    @CsvSource(value = {"habilitado,APLICA", "deshabilitado,NO_APLICA", "?,INDETERMINADA"}, nullValues = "?")
    void compruebaLaConfiguracionCuandoEsUnRequisito(String valor, Aplicabilidad esperado) {
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(
                new CondicionConfiguracion(apache, new RequisitoConfiguracion("modulo", "habilitado"))));
        Map<Software, Map<String, String>> configuracion = valor == null
                ? Map.of() : Map.of(apache, Map.of("modulo", valor));
        Assertions.assertEquals(esperado, vulnerabilidad.evaluarAplicabilidad(new Contexto(Map.of(), Map.of(), configuracion)));
    }

    @Test
    void evaluaPresenciaVersionYConfiguracionEnEseOrdenAunqueSeRecibanDesordenadas() {
        List<TipoCondicion> recorrido = new ArrayList<>();
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(
                condicionRegistrada(TipoCondicion.CONFIGURACION, recorrido),
                condicionRegistrada(TipoCondicion.VERSION, recorrido),
                condicionRegistrada(TipoCondicion.PRESENCIA, recorrido)));

        Assertions.assertEquals(Aplicabilidad.APLICA, vulnerabilidad.evaluarAplicabilidad(vacio));
        Assertions.assertEquals(List.of(TipoCondicion.PRESENCIA, TipoCondicion.VERSION, TipoCondicion.CONFIGURACION), recorrido);
    }

    @Test
    void conservaLasCondicionesAunqueSeModifiqueLaColeccionOriginal() {
        List<Condicion> condiciones = new ArrayList<>(List.of(new CondicionPresencia(apache)));
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(condiciones);
        condiciones.clear();
        Assertions.assertEquals(Aplicabilidad.APLICA, vulnerabilidad.evaluarAplicabilidad(new Contexto(Map.of(apache, true), Map.of(), Map.of())));
    }

    @Test
    void noPermiteCondicionesIncompletas() {
        Assertions.assertThrows(NullPointerException.class, () -> new CondicionPresencia(null));
        Assertions.assertThrows(NullPointerException.class, () -> new CondicionVersion(null, new RequisitoVersion("1")));
        Assertions.assertThrows(NullPointerException.class, () -> new CondicionVersion(apache, null));
        Assertions.assertThrows(NullPointerException.class,
                () -> new CondicionConfiguracion(null, new RequisitoConfiguracion("opcion", "valor")));
        Assertions.assertThrows(NullPointerException.class, () -> new CondicionConfiguracion(apache, null));
        Assertions.assertThrows(NullPointerException.class, () -> new Vulnerabilidad(null));
        Assertions.assertThrows(NullPointerException.class, () -> new Vulnerabilidad(Arrays.asList((Condicion) null)));
        Assertions.assertThrows(NullPointerException.class, () -> new Vulnerabilidad(List.of()).evaluarAplicabilidad(null));
    }

    @Test
    void seleccionaSoloPruebasAsociadasConRequisitosCumplidos() {
        Prueba pertinente = new Prueba("Comprobar el servidor", "guia-servidor",
                List.of(new CondicionPresencia(apache)));
        Prueba incompatible = new Prueba("Comprobar el módulo", "guia-servidor", List.of(
                new CondicionConfiguracion(apache, new RequisitoConfiguracion("modulo", "habilitado"))));
        Prueba desconocida = new Prueba("Comprobar una versión", "guia-versiones", List.of(
                new CondicionVersion(apache, new RequisitoVersion("2.4.1"))));
        Prueba sinCondiciones = new Prueba("Revisar un procedimiento", "guia-general", List.of());
        Prueba deOtraVulnerabilidad = new Prueba("Otra comprobación", "otra-guia",
                List.of(new CondicionPresencia(apache)));
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(),
                List.of(pertinente, incompatible, desconocida, sinCondiciones));
        Contexto contexto = new Contexto(Map.of(apache, true), Map.of(),
                Map.of(apache, Map.of("modulo", "deshabilitado")));

        Assertions.assertEquals(List.of(pertinente), vulnerabilidad.seleccionarPruebasPara(contexto));
        Assertions.assertEquals(List.of(deOtraVulnerabilidad),
                new Vulnerabilidad(List.of(), List.of(deOtraVulnerabilidad)).seleccionarPruebasPara(contexto));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, desconocida.evaluarPertinencia(contexto));
    }

    @Test
    void conservaLasReferenciasDeDistintosProcedimientosDelMismoDocumento() {
        Prueba primera = new Prueba("Comprobar el acceso", "guia-servidor",
                List.of(new CondicionPresencia(apache)));
        Prueba segunda = new Prueba("Revisar la respuesta", "guia-servidor",
                List.of(new CondicionPresencia(apache)));
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(), List.of(primera, segunda));

        List<Prueba> seleccionadas = vulnerabilidad.seleccionarPruebasPara(
                new Contexto(Map.of(apache, true), Map.of(), Map.of()));

        Assertions.assertEquals(List.of("Comprobar el acceso", "Revisar la respuesta"),
                seleccionadas.stream().map(Prueba::nombreProcedimiento).toList());
        Assertions.assertEquals(List.of("guia-servidor", "guia-servidor"),
                seleccionadas.stream().map(Prueba::idDocumento).toList());
    }

    @Test
    void sinPruebasAsociadasDevuelveUnaColeccionVacia() {
        Assertions.assertTrue(new Vulnerabilidad(List.of()).seleccionarPruebasPara(vacio).isEmpty());
    }

    @Test
    void asociarPruebasNoModificaLaEvaluacionDeAplicabilidad() {
        Prueba prueba = new Prueba("Comprobar la versión", "guia-servidor", List.of(
                new CondicionVersion(apache, new RequisitoVersion("2.4.1"))));
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(
                List.of(new CondicionPresencia(apache)), List.of(prueba));
        Contexto contexto = new Contexto(Map.of(apache, true), Map.of(), Map.of());

        Assertions.assertEquals(Aplicabilidad.APLICA, vulnerabilidad.evaluarAplicabilidad(contexto));
        Assertions.assertTrue(vulnerabilidad.seleccionarPruebasPara(contexto).isEmpty());
    }

    @Test
    void conservaLasAsociacionesAunqueSeModifiqueLaColeccionOriginal() {
        Prueba prueba = new Prueba("Comprobar el servidor", "guia-servidor",
                List.of(new CondicionPresencia(apache)));
        List<Prueba> asociadas = new ArrayList<>(List.of(prueba));
        Vulnerabilidad vulnerabilidad = new Vulnerabilidad(List.of(), asociadas);
        asociadas.clear();

        Assertions.assertEquals(List.of(prueba), vulnerabilidad.seleccionarPruebasPara(
                new Contexto(Map.of(apache, true), Map.of(), Map.of())));
    }

    @Test
    void rechazaAsociacionesOContextoNulosAlSeleccionar() {
        Assertions.assertThrows(NullPointerException.class, () -> new Vulnerabilidad(List.of(), null));
        Assertions.assertThrows(NullPointerException.class,
                () -> new Vulnerabilidad(List.of(), Arrays.asList((Prueba) null)));
        Assertions.assertThrows(NullPointerException.class,
                () -> new Vulnerabilidad(List.of()).seleccionarPruebasPara(null));
    }

    private Condicion condicionRegistrada(TipoCondicion tipo, List<TipoCondicion> recorrido) {
        return new Condicion() {
            @Override
            public TipoCondicion tipo() {
                return tipo;
            }

            @Override
            public ResultadoVerificacion verificar(Contexto contexto) {
                recorrido.add(tipo);
                return ResultadoVerificacion.CUMPLE;
            }
        };
    }
}
