package com.rag.dominio;

import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.dto.RespuestaConsulta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PruebaDominioLuchadores {

    @Test
    void construyeConceptosValidosDelDominio() {
        CategoriaPeso categoria = new CategoriaPeso("Light Heavyweight");
        EstiloPelea estilo = new EstiloPelea("Grappler");
        Guardia guardia = new Guardia("Southpaw");

        assertEquals("Light Heavyweight", categoria.nombre());
        assertEquals("Grappler", estilo.nombre());
        assertEquals("Southpaw", guardia.nombre());
        assertThrows(
                IllegalArgumentException.class,
                () -> new CategoriaPeso(" "));
        assertThrows(
                IllegalArgumentException.class,
                () -> new EstiloPelea(null));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Guardia(""));
    }

    @Test
    void normalizaYProtegeLaConsistenciaDelRecord() {
        RecordCombates recordCalculado = RecordCombates.normalizado(
                null,
                2,
                1,
                4,
                3,
                2);

        assertEquals(9, recordCalculado.victorias());
        assertEquals(12, recordCalculado.totalCombates());

        RecordCombates recordCorregido = RecordCombates.normalizado(
                5,
                1,
                0,
                4,
                3,
                1);
        assertNull(recordCorregido.victoriasPorKo());
        assertNull(recordCorregido.victoriasPorSumision());
        assertNull(recordCorregido.victoriasPorDecision());

        assertThrows(
                IllegalArgumentException.class,
                () -> new RecordCombates(
                        -1,
                        0,
                        0,
                        null,
                        null,
                        null));
    }

    @Test
    void validaQueLosDatosRepresentenUnPerfilDeLuchador() {
        CriterioPerfilLuchador criterio =
                new CriterioPerfilLuchador();
        Luchador perfilValido = Luchador.builder()
                .nombre("Ilia Topuria")
                .categoriaPeso("Featherweight")
                .estiloPelea("Grappler/Striker")
                .build();
        Luchador perfilInsuficiente = Luchador.builder()
                .nombre("Nombre aislado")
                .build();

        assertTrue(criterio.seCumplePara(perfilValido));
        assertFalse(criterio.seCumplePara(perfilInsuficiente));
    }

    @Test
    void cubreLasAlternativasDeValidacionDeLosConceptos() {
        assertThrows(IllegalArgumentException.class, () -> new CategoriaPeso(null));
        assertThrows(IllegalArgumentException.class, () -> new EstiloPelea("   "));
        assertThrows(IllegalArgumentException.class, () -> new Guardia(null));

        assertThrows(IllegalArgumentException.class,
                () -> new RecordCombates(1, 0, 0, 2, 0, 0));

        RecordCombates vacio = new RecordCombates(null, null, null, null, null, null);
        RecordCombates soloDerrotas = new RecordCombates(null, 1, null, null, null, null);
        RecordCombates soloEmpates = new RecordCombates(null, null, 1, null, null, null);
        assertFalse(vacio.contieneResultados());
        assertTrue(soloDerrotas.contieneResultados());
        assertTrue(soloEmpates.contieneResultados());
        assertEquals(1, RecordCombates.normalizado(null, null, null, 1, null, null).victoriasDesglosadas());
    }

    @Test
    void validaTodosLosCaminosDelCriterioDePerfil() {
        CriterioPerfilLuchador criterio = new CriterioPerfilLuchador();

        assertFalse(criterio.seCumplePara(null));
        assertFalse(criterio.seCumplePara(Luchador.builder().nombre(null).build()));
        assertFalse(criterio.seCumplePara(Luchador.builder().nombre("  ").build()));
        assertFalse(criterio.seCumplePara(Luchador.builder()
                .nombre("Sin señales")
                .nacionalidad("  ")
                .build()));

        assertTrue(criterio.seCumplePara(Luchador.builder()
                .nombre("Perfil completo")
                .nacionalidad("Georgia")
                .guardia("Orthodox")
                .fechaNacimiento(LocalDate.of(1990, 1, 1))
                .altura(170)
                .victoriasTotales(1)
                .build()));
        assertTrue(criterio.seCumplePara(Luchador.builder()
                .nombre("Perfil con alcance")
                .alcance(180)
                .derrotasTotales(1)
                .build()));
    }

    @Test
    void luchadorToleraValoresVaciosYActualizacionesNulas() {
        Luchador luchador = Luchador.builder()
                .categoriaPeso(" ")
                .guardia(" ")
                .estiloPelea("Grappler//Striker")
                .build();

        assertNull(luchador.categoriaPeso());
        assertNull(luchador.guardia());
        assertEquals(2, luchador.estilosPelea().size());

        luchador.actualizarEstilosPelea(null);
        assertTrue(luchador.estilosPelea().isEmpty());
        luchador.actualizarEstilosPelea(Set.of());
        assertTrue(luchador.estilosPelea().isEmpty());
        luchador.actualizarRecord(null);
        assertFalse(luchador.recordCombates().contieneResultados());
    }

    @Test
    void validaParametrosDeIngestaYRespuestaSinCitas() {
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(0, 100, 0));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(1, 100, -1));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(1, 100, 100));
        assertEquals(0, new ParametrosIngesta(1, 100, 0).solapamiento());

        assertTrue(new RespuestaConsulta("respuesta", null).citas().isEmpty());
    }
}
