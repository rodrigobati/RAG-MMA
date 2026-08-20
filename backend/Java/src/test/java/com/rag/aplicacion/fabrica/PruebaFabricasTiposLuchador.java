package com.rag.aplicacion.fabrica;

import com.rag.dominio.CategoriaPeso;
import com.rag.dominio.EstiloPelea;
import com.rag.dominio.Guardia;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PruebaFabricasTiposLuchador {

    private final FabricaCategoriaPeso fabricaCategoriaPeso =
            new FabricaCategoriaPeso();
    private final FabricaEstilosPelea fabricaEstilosPelea =
            new FabricaEstilosPelea();
    private final FabricaGuardia fabricaGuardia =
            new FabricaGuardia();

    @Test
    void construyeUnaCategoriaDesdeSusDistintasExpresiones() {
        CategoriaPeso categoria = fabricaCategoriaPeso
                .crearDesde("Compite en peso semipesado")
                .orElseThrow();

        assertEquals(
                new CategoriaPeso("Light Heavyweight"),
                categoria);
        assertTrue(fabricaCategoriaPeso.apareceEn(
                categoria,
                "Su categoria es Light Heavyweight"));
    }

    @Test
    void noConfundePesoSemipesadoConPesoPesado() {
        Set<CategoriaPeso> categorias = fabricaCategoriaPeso
                .crearTodasDesde("Luchadores de Light Heavyweight");

        assertEquals(
                Set.of(new CategoriaPeso("Light Heavyweight")),
                categorias);
    }

    @Test
    void construyeEstilosRespaldadosPorElTextoFuente() {
        Set<EstiloPelea> estilos = fabricaEstilosPelea
                .crearRespaldadosPor(
                        "striker y grappler",
                        "Combina grappling con boxeo");

        assertEquals(
                Set.of(
                        new EstiloPelea("Grappler"),
                        new EstiloPelea("Striker")),
                estilos);
    }

    @Test
    void construyeUnaGuardiaDesdeUnaExpresionReconocida() {
        Guardia guardia = fabricaGuardia
                .crearDesde("Utiliza guardia zurda")
                .orElseThrow();

        assertEquals(new Guardia("Southpaw"), guardia);
        assertTrue(fabricaGuardia.apareceEn(
                guardia,
                "Su postura declarada es Southpaw"));
    }

    @Test
    void noConstruyeTiposDesconocidos() {
        assertTrue(fabricaCategoriaPeso
                .crearDesde("categoria inexistente")
                .isEmpty());
        assertTrue(fabricaEstilosPelea
                .crearDesde("estilo inexistente")
                .isEmpty());
        assertTrue(fabricaGuardia
                .crearDesde("guardia inexistente")
                .isEmpty());
    }

    @Test
    void respaldaUnEstiloCompletoSoloConDosEstilosConcretos() {
        assertEquals(
                Set.of(new EstiloPelea("All-around")),
                fabricaEstilosPelea.crearRespaldadosPor(
                        "peleador completo",
                        "Combina grappling y boxeo"));
        assertTrue(fabricaEstilosPelea.crearRespaldadosPor(
                "peleador completo",
                "Solo practica boxeo").isEmpty());
        assertTrue(fabricaEstilosPelea.crearRespaldadosPor(
                "wrestler",
                "Solo practica boxeo").isEmpty());
    }

    @Test
    void eliminaLaGeneralizacionCuandoHayUnEstiloConcreto() {
        assertEquals(
                Set.of(new EstiloPelea("Grappler")),
                fabricaEstilosPelea.crearDesde("peleador completo y grappler"));
    }

    @Test
    void distingueSemipesadoDeUnaMencionAdicionalDePesoPesado() {
        assertEquals(
                Set.of(
                        new CategoriaPeso("Light Heavyweight"),
                        new CategoriaPeso("Heavyweight")),
                fabricaCategoriaPeso.crearTodasDesde(
                        "Compara Light Heavyweight con Heavyweight"));
        assertTrue(fabricaCategoriaPeso.apareceEn(null, "peso pluma") == false);
        assertTrue(fabricaCategoriaPeso.apareceEn(
                new CategoriaPeso("No registrada"), "No registrada") == false);
        assertTrue(fabricaGuardia.apareceEn(null, "southpaw") == false);
    }
}
