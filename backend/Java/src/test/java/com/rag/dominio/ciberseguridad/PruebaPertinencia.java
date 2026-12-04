package com.rag.dominio.ciberseguridad;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.lang.module.ModuleDescriptor;

class PruebaPertinencia {

    private Software servidor = new Software("Proyecto de ejemplo", "Servidor de prueba");
    private Contexto vacio = new Contexto(Map.of(), Map.of(), Map.of());

    @Test
    void recomiendaElProcedimientoCuandoCumpleSusRequisitosDocumentados() {
        Prueba prueba = new Prueba("Comprobar un recurso protegido", "guia-servidor", List.of(
                new CondicionConfiguracion(servidor, new RequisitoConfiguracion("modulo", "habilitado")),
                new CondicionVersion(servidor, new RequisitoVersion("2.4.0", true, "2.4.3", false,
                        Comparator.comparing(ModuleDescriptor.Version::parse))),
                new CondicionPresencia(servidor)));
        Contexto contexto = new Contexto(Map.of(servidor, true), Map.of(servidor, "2.4.1"),
                Map.of(servidor, Map.of("modulo", "habilitado")));

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, prueba.evaluarPertinencia(contexto));
        Assertions.assertEquals("Comprobar un recurso protegido", prueba.nombreProcedimiento());
        Assertions.assertEquals("guia-servidor", prueba.idDocumento());
    }

    @Test
    void unRequisitoIncumplidoPrevaleceSobreLaInformacionDesconocida() {
        Prueba prueba = new Prueba("Comprobar el módulo", "guia-servidor", List.of(
                new CondicionVersion(servidor, new RequisitoVersion("2.4.1")),
                new CondicionConfiguracion(servidor, new RequisitoConfiguracion("modulo", "habilitado"))));
        Contexto contexto = new Contexto(Map.of(), Map.of(),
                Map.of(servidor, Map.of("modulo", "deshabilitado")));

        Assertions.assertEquals(ResultadoVerificacion.NO_CUMPLE, prueba.evaluarPertinencia(contexto));
    }

    @Test
    void noConfundeLaAusenciaConocidaConLaFaltaDeInformacion() {
        Prueba prueba = new Prueba("Comprobar el servidor", "guia-servidor",
                List.of(new CondicionPresencia(servidor)));

        Assertions.assertEquals(ResultadoVerificacion.NO_CUMPLE,
                prueba.evaluarPertinencia(new Contexto(Map.of(servidor, false), Map.of(), Map.of())));
        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO, prueba.evaluarPertinencia(vacio));
    }

    @Test
    void omiteLosRequisitosQueElProcedimientoNoEstablece() {
        Prueba prueba = new Prueba("Comprobar el servidor", "guia-servidor",
                List.of(new CondicionPresencia(servidor)));

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE,
                prueba.evaluarPertinencia(new Contexto(Map.of(servidor, true), Map.of(), Map.of())));
    }

    @Test
    void sinCondicionesDocumentadasLaPertinenciaEsDesconocida() {
        Prueba prueba = new Prueba("Comprobar el servidor", "guia-servidor", List.of());

        Assertions.assertEquals(ResultadoVerificacion.DESCONOCIDO,
                prueba.evaluarPertinencia(new Contexto(Map.of(servidor, true), Map.of(), Map.of())));
    }

    @Test
    void conservaSusRequisitosAunqueSeModifiqueLaColeccionOriginal() {
        List<Condicion> condiciones = new ArrayList<>(List.of(new CondicionPresencia(servidor)));
        Prueba prueba = new Prueba("Comprobar el servidor", "guia-servidor", condiciones);
        condiciones.clear();

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE,
                prueba.evaluarPertinencia(new Contexto(Map.of(servidor, true), Map.of(), Map.of())));
    }

    @Test
    void evaluaPresenciaVersionYConfiguracionEnElOrdenAcordado() {
        List<TipoCondicion> recorrido = new ArrayList<>();
        Prueba prueba = new Prueba("Comprobar el servidor", "guia-servidor", List.of(
                condicionRegistrada(TipoCondicion.CONFIGURACION, recorrido),
                condicionRegistrada(TipoCondicion.VERSION, recorrido),
                condicionRegistrada(TipoCondicion.PRESENCIA, recorrido)));

        Assertions.assertEquals(ResultadoVerificacion.CUMPLE, prueba.evaluarPertinencia(vacio));
        Assertions.assertEquals(
                List.of(TipoCondicion.PRESENCIA, TipoCondicion.VERSION, TipoCondicion.CONFIGURACION), recorrido);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void requiereUnProcedimientoYUnDocumentoIdentificables(String valor) {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Prueba(valor, "guia", List.of()));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Prueba("Procedimiento", valor, List.of()));
    }

    @Test
    void rechazaCondicionesOContextoNulos() {
        Assertions.assertThrows(NullPointerException.class, () -> new Prueba("Procedimiento", "guia", null));
        Assertions.assertThrows(NullPointerException.class,
                () -> new Prueba("Procedimiento", "guia", Arrays.asList((Condicion) null)));
        Assertions.assertThrows(NullPointerException.class,
                () -> new Prueba("Procedimiento", "guia", List.of()).evaluarPertinencia(null));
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
