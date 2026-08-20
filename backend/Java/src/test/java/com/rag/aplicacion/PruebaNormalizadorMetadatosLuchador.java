package com.rag.aplicacion;

import com.rag.aplicacion.fabrica.FabricaCategoriaPeso;
import com.rag.aplicacion.fabrica.FabricaEstilosPelea;
import com.rag.aplicacion.fabrica.FabricaGuardia;
import com.rag.dominio.CategoriaPeso;
import com.rag.dominio.EstiloPelea;
import com.rag.dominio.Guardia;
import com.rag.dominio.Luchador;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PruebaNormalizadorMetadatosLuchador {

    private final NormalizadorMetadatosLuchador normalizador =
            new NormalizadorMetadatosLuchador(
                    new FabricaCategoriaPeso(),
                    new FabricaEstilosPelea(),
                    new FabricaGuardia());

    @Test
    void conservaYCanonizaMetadatosRespaldadosPorLaFuente() {
        Luchador luchador = Luchador.builder()
                .idDocumento("  ilia-profile  ")
                .nombre("  Ilia Topuria  ")
                .apodo("El Matador")
                .fechaNacimiento(LocalDate.of(1997, 7, 21))
                .nacionalidad("georgiano")
                .categoriaPeso("peso pluma")
                .guardia("ortodoxo")
                .altura(170)
                .alcance(175)
                .victoriasTotales(16)
                .derrotasTotales(0)
                .empatesTotales(0)
                .victoriasKo(6)
                .victoriasSumision(4)
                .victoriasDecision(6)
                .estiloPelea("striker y grappler")
                .debutUfc(LocalDate.of(2020, 10, 10))
                .poseeTitulo(true)
                .posicionRanking(1)
                .notas("  Perfil tecnico  ")
                .build();
        String fuente = """
                Ilia Topuria, apodo El Matador.
                Fecha de nacimiento: 1997-07-21. Nacionalidad: georgiano.
                Categoria: peso pluma. Guardia ortodoxa. Altura: 170 cm. Alcance: 175 cm.
                Record: 16 victorias, 0 derrotas y 0 empates.
                Consiguio 6 por KO, 4 sumisiones y 6 decisiones.
                Su estilo combina boxeo, striking, grappling y jiu-jitsu.
                Debut UFC: 2020-10-10. Campeon actual. Ranking: 1.
                """;

        Luchador normalizado = normalizador.normalizar(luchador, fuente);

        assertEquals("ilia-profile", normalizado.idDocumento());
        assertEquals("Ilia Topuria", normalizado.nombre());
        assertEquals("El Matador", normalizado.apodo());
        assertEquals("Georgia", normalizado.nacionalidad());
        assertEquals(
                new CategoriaPeso("Featherweight"),
                normalizado.categoriaPeso());
        assertEquals(
                new Guardia("Orthodox"),
                normalizado.guardia());
        assertEquals(
                Set.of(
                        new EstiloPelea("Grappler"),
                        new EstiloPelea("Striker")),
                normalizado.estilosPelea());
        assertEquals(16, normalizado.victoriasTotales());
        assertTrue(normalizado.poseeTitulo());
        assertEquals("Perfil tecnico", normalizado.notas());
    }

    @Test
    void eliminaMetadatosSinEvidenciaEnLaFuente() {
        Luchador luchador = Luchador.builder()
                .idDocumento("test")
                .nombre("Test Luchador")
                .apodo("Inventado")
                .fechaNacimiento(LocalDate.of(1990, 1, 1))
                .nacionalidad("Spain")
                .categoriaPeso("Heavyweight")
                .guardia("Southpaw")
                .altura(190)
                .victoriasTotales(20)
                .estiloPelea("Wrestler")
                .poseeTitulo(true)
                .build();

        Luchador normalizado = normalizador.normalizar(luchador, "Perfil general de Test Luchador.");

        assertNull(normalizado.apodo());
        assertNull(normalizado.fechaNacimiento());
        assertNull(normalizado.nacionalidad());
        assertNull(normalizado.categoriaPeso());
        assertNull(normalizado.guardia());
        assertNull(normalizado.altura());
        assertNull(normalizado.victoriasTotales());
        assertTrue(normalizado.estilosPelea().isEmpty());
        assertNull(normalizado.poseeTitulo());
    }

    @Test
    void descartaDesgloseDeVictoriasSiSuperaElTotal() {
        Luchador luchador = Luchador.builder()
                .idDocumento("test")
                .nombre("Test Luchador")
                .victoriasTotales(10)
                .victoriasKo(8)
                .victoriasSumision(5)
                .victoriasDecision(1)
                .build();

        Luchador normalizado = normalizador.normalizar(
                luchador,
                "Victorias: 10. KO: 8. Sumisiones: 5. Decisiones: 1.");

        assertEquals(10, normalizado.victoriasTotales());
        assertNull(normalizado.victoriasKo());
        assertNull(normalizado.victoriasSumision());
        assertNull(normalizado.victoriasDecision());
        assertFalse(Boolean.TRUE.equals(normalizado.poseeTitulo()));
    }

    @Test
    void aceptaUnaEntradaNula() {
        assertNull(normalizador.normalizar(null, null));
    }

    @Test
    void interpretaDistintasFormasDeExpresarLaNacionalidad() {
        Luchador brasileno = normalizador.normalizar(
                Luchador.builder().nombre("A").nacionalidad("Brasil").build(),
                "Es un peleador brasileno de MMA.");
        Luchador ruso = normalizador.normalizar(
                Luchador.builder().nombre("B").nacionalidad("Rusia").build(),
                "El atleta es ruso y compite profesionalmente.");
        Luchador mexicano = normalizador.normalizar(
                Luchador.builder().nombre("C").build(),
                "Nacio en Mexico y luego se traslado a Estados Unidos.");
        Luchador australiano = normalizador.normalizar(
                Luchador.builder().nombre("D").nacionalidad("Australia").build(),
                "Representa a Australia en competencias internacionales.");

        assertEquals("Brazil", brasileno.nacionalidad());
        assertEquals("Russia", ruso.nacionalidad());
        assertEquals("Mexico", mexicano.nacionalidad());
        assertEquals("Australia", australiano.nacionalidad());
    }

    @Test
    void descartaApodosVaciosYCanonizaCategoriaDesdeLaFuente() {
        Luchador luchador = Luchador.builder()
                .nombre("Prueba")
                .apodo("''")
                .categoriaPeso("categoria desconocida")
                .guardia("guardia desconocida")
                .build();

        Luchador normalizado = normalizador.normalizar(
                luchador,
                "Compite en peso mosca.");

        assertNull(normalizado.apodo());
        assertEquals(new CategoriaPeso("Flyweight"), normalizado.categoriaPeso());
        assertNull(normalizado.guardia());
    }

    @Test
    void descartaFechasFueraDeRangoPorAmbosExtremos() {
        LocalDate hoy = LocalDate.now();
        Luchador demasiadoJoven = normalizador.normalizar(
                Luchador.builder()
                        .nombre("Joven")
                        .fechaNacimiento(hoy.minusYears(10))
                        .build(),
                "Fecha de nacimiento: " + hoy.minusYears(10));
        Luchador demasiadoMayor = normalizador.normalizar(
                Luchador.builder()
                        .nombre("Mayor")
                        .fechaNacimiento(hoy.minusYears(100))
                        .build(),
                "Fecha de nacimiento: " + hoy.minusYears(100));
        Luchador debutFuturo = normalizador.normalizar(
                Luchador.builder()
                        .nombre("Futuro")
                        .debutUfc(hoy.plusDays(1))
                        .build(),
                "Debut UFC: " + hoy.plusDays(1));
        LocalDate nacimiento = LocalDate.of(2000, 1, 1);
        Luchador debutPrecoz = normalizador.normalizar(
                Luchador.builder()
                        .nombre("Precoz")
                        .fechaNacimiento(nacimiento)
                        .debutUfc(LocalDate.of(2010, 1, 1))
                        .build(),
                "Fecha de nacimiento: 2000-01-01. Debut UFC: 2010-01-01.");

        assertNull(demasiadoJoven.fechaNacimiento());
        assertNull(demasiadoMayor.fechaNacimiento());
        assertNull(debutFuturo.debutUfc());
        assertNull(debutPrecoz.debutUfc());
    }

    @Test
    void admiteEvidenciaAnualYDescartaNumerosPorAmbosExtremos() {
        Luchador luchador = Luchador.builder()
                .nombre("Rangos")
                .fechaNacimiento(LocalDate.of(1990, 6, 15))
                .altura(119)
                .alcance(261)
                .posicionRanking(0)
                .build();

        Luchador normalizado = normalizador.normalizar(
                luchador,
                "Fecha de nacimiento 1990. Altura 119. Alcance 261. Ranking 0.");

        assertEquals(LocalDate.of(1990, 6, 15), normalizado.fechaNacimiento());
        assertNull(normalizado.altura());
        assertNull(normalizado.alcance());
        assertNull(normalizado.posicionRanking());
    }

    @Test
    void conservaLaAusenciaExplicitaDeTituloYLimitaLasNotas() {
        Luchador luchador = Luchador.builder()
                .idDocumento("unknown")
                .nombre("null")
                .poseeTitulo(false)
                .notas("x".repeat(2500))
                .build();

        Luchador normalizado = normalizador.normalizar(
                luchador,
                "No es campeon y compite sin titulo.");

        assertNull(normalizado.idDocumento());
        assertNull(normalizado.nombre());
        assertFalse(normalizado.poseeTitulo());
        assertEquals(2000, normalizado.notas().length());
    }
}
