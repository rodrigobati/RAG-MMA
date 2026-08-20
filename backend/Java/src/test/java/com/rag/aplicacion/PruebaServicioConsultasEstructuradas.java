package com.rag.aplicacion;

import com.rag.aplicacion.fabrica.FabricaCategoriaPeso;
import com.rag.aplicacion.fabrica.FabricaEstilosPelea;
import com.rag.dominio.Luchador;
import com.rag.aplicacion.modelo.ResultadoConsultaEstructurada;
import com.rag.repositorio.RepositorioLuchadores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioConsultasEstructuradas {

    @Mock
    private RepositorioLuchadores repositorio;

    private ServicioConsultasEstructuradas servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioConsultasEstructuradas(
                repositorio,
                new FabricaCategoriaPeso(),
                new FabricaEstilosPelea());
    }

    @Test
    void cuentaTodosLosLuchadoresYDevuelveSusIdsDocumento() {
        when(repositorio.buscarTodos()).thenReturn(List.of(
                luchador("ilia", "Ilia Topuria", 16),
                luchador("merab", "Merab Dvalishvili", 19)));

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias("Cuantos luchadores hay?");

        assertTrue(resultado.interpretada());
        assertTrue(resultado.respuesta().contains("2 peleador(es)"));
        assertEquals(List.of("ilia", "merab"), resultado.idsDocumentos());
    }

    @Test
    void ejecutaComparacionNumericaDeVictorias() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarTodos()).thenReturn(List.of());
        when(repositorio.buscarPorVictoriasMayoresA(15)).thenReturn(List.of(ilia));

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Que peleadores tienen mas de 15 victorias?");

        assertTrue(resultado.interpretada());
        assertEquals(List.of("ilia"), resultado.idsDocumentos());
        verify(repositorio).buscarPorVictoriasMayoresA(15);
    }

    @Test
    void combinaFiltrosDeNacionalidadYVictoriasPorInterseccion() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        Luchador otroLuchador = luchador("otro", "Otro Luchador", 20);
        when(repositorio.buscarTodos()).thenReturn(List.of());
        when(repositorio.buscarPorVictoriasMayoresA(15)).thenReturn(List.of(ilia, otroLuchador));
        when(repositorio.buscarPorNacionalidadParcial("georgia")).thenReturn(List.of(ilia));

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Lista georgianos con mas de 15 victorias");

        assertEquals(List.of("ilia"), resultado.idsDocumentos());
        assertFalse(resultado.respuesta().contains("Otro Luchador"));
    }

    @Test
    void devuelveDatoEstructuradoIndividual() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarTodos()).thenReturn(List.of(ilia));

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Cuantas victorias tiene Ilia Topuria?");

        assertTrue(resultado.interpretada());
        assertEquals(List.of("ilia"), resultado.idsDocumentos());
        assertTrue(resultado.respuesta().contains("Ilia Topuria tiene 16 victorias registradas"));
    }

    @Test
    void marcaPreguntaEstructuradaDesconocidaComoNoInterpretada() {
        when(repositorio.buscarTodos()).thenReturn(List.of());

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias("Color favorito del arbitro");

        assertFalse(resultado.interpretada());
        assertTrue(resultado.idsDocumentos().isEmpty());
    }

    @Test
    void usaLasFabricasParaInterpretarCategoriaYEstilo() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarTodos()).thenReturn(List.of());
        when(repositorio.buscarPorCategoriaPeso("Featherweight"))
                .thenReturn(List.of(ilia));
        when(repositorio.buscarPorEstiloPeleaParcial("Grappler"))
                .thenReturn(List.of(ilia));

        ResultadoConsultaEstructurada resultado =
                servicio.ejecutarConsultaEstructuradaConCoincidencias(
                        "Lista los grappler de peso pluma");

        assertEquals(List.of("ilia"), resultado.idsDocumentos());
        verify(repositorio).buscarPorCategoriaPeso("Featherweight");
        verify(repositorio).buscarPorEstiloPeleaParcial("Grappler");
    }

    @Test
    void interpretaLosTresTiposDeFiltroPorFechaDeNacimiento() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarNacidosDespuesDe(LocalDate.of(1990, 1, 1))).thenReturn(List.of(ilia));
        when(repositorio.buscarNacidosAntesDe(LocalDate.of(1990, 12, 31))).thenReturn(List.of(ilia));
        when(repositorio.buscarNacidosEntre(LocalDate.of(1990, 1, 1), LocalDate.of(1990, 12, 31)))
                .thenReturn(List.of(ilia));

        assertEquals(List.of("ilia"), servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Luchadores nacidos despues de 1990").idsDocumentos());
        assertEquals(List.of("ilia"), servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Luchadores nacidos antes de 1990").idsDocumentos());
        assertEquals(List.of("ilia"), servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Luchadores nacidos en 1990").idsDocumentos());
    }

    @Test
    void interpretaTodosLosOperadoresNumericosParaVictorias() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarPorVictoriasMayoresOIgualesA(10)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorVictoriasMenoresOIgualesA(10)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorVictoriasMenoresA(10)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorVictoriasTotales(10)).thenReturn(List.of(ilia));

        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con al menos 10 victorias").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con como maximo 10 victorias").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con menos de 10 victorias").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con exactamente 10 victorias").interpretada());
    }

    @Test
    void interpretaTodosLosOperadoresNumericosParaDerrotas() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarPorDerrotasMayoresA(3)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorDerrotasMayoresOIgualesA(3)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorDerrotasMenoresA(3)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorDerrotasMenoresOIgualesA(3)).thenReturn(List.of(ilia));
        when(repositorio.buscarPorDerrotasTotales(3)).thenReturn(List.of(ilia));

        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con mas de 3 derrotas").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con al menos 3 derrotas").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con menos de 3 derrotas").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con como maximo 3 derrotas").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores con exactamente 3 derrotas").interpretada());
    }

    @Test
    void interpretaTituloAusenteTituloPresenteYRanking() {
        Luchador ilia = luchador("ilia", "Ilia Topuria", 16);
        when(repositorio.buscarConTitulo()).thenReturn(List.of(ilia));
        when(repositorio.buscarSinTitulo()).thenReturn(List.of(ilia));
        when(repositorio.buscarPorPosicionRankingHasta(5)).thenReturn(List.of(ilia));

        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Lista de campeones").respuesta().contains("campeones actuales"));
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Lista de peleadores sin titulo").respuesta().contains("sin titulo actual"));
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Peleadores del top 5 del ranking").respuesta().contains("ranking top 5"));
    }

    @Test
    void formateaUnListadoCompletoConTodosLosDatosDisponibles() {
        Luchador ilia = Luchador.builder()
                .idDocumento("ilia")
                .nombre("Ilia Topuria")
                .apodo("El Matador")
                .fechaNacimiento(LocalDate.of(1997, 1, 21))
                .nacionalidad("Georgia")
                .categoriaPeso("Featherweight")
                .victoriasTotales(16)
                .derrotasTotales(0)
                .empatesTotales(1)
                .estiloPelea("Grappler/Striker")
                .poseeTitulo(true)
                .build();
        when(repositorio.buscarTodos()).thenReturn(List.of(ilia));

        String respuesta = servicio.ejecutarConsultaEstructurada("Dame la lista");

        assertTrue(respuesta.contains("Listado completo de peleadores"));
        assertTrue(respuesta.contains("El Matador"));
        assertTrue(respuesta.contains("1997-01-21"));
        assertTrue(respuesta.contains("Featherweight"));
        assertTrue(respuesta.contains("16-0-1"));
        assertTrue(respuesta.contains("Grappler/Striker"));
        assertTrue(respuesta.contains("Campeón actual"));
    }

    @Test
    void informaCuandoUnFiltroInterpretadoNoTieneResultados() {
        when(repositorio.buscarPorCategoriaPeso("Flyweight")).thenReturn(List.of());

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Lista de peso mosca");

        assertTrue(resultado.interpretada());
        assertTrue(resultado.respuesta().startsWith("No se encontraron peleadores"));
    }

    @Test
    void respondeTodosLosCamposIndividualesDeUnLuchador() {
        Luchador ilia = Luchador.builder()
                .idDocumento("ilia")
                .nombre("Ilia Topuria")
                .fechaNacimiento(LocalDate.of(1997, 1, 21))
                .nacionalidad("Georgia")
                .categoriaPeso("Featherweight")
                .guardia("Orthodox")
                .altura(170)
                .alcance(175)
                .victoriasTotales(16)
                .derrotasTotales(0)
                .empatesTotales(1)
                .estiloPelea("Grappler/Striker")
                .poseeTitulo(true)
                .posicionRanking(1)
                .build();
        when(repositorio.buscarTodos()).thenReturn(List.of(ilia));

        assertTrue(respuestaIndividual("Cual es el record de Ilia Topuria?").contains("16-0-1"));
        assertTrue(respuestaIndividual("Cuantas derrotas tiene Ilia Topuria?").contains("0 derrotas"));
        assertTrue(respuestaIndividual("Cuantos empates tiene Ilia Topuria?").contains("1 empates"));
        assertTrue(respuestaIndividual("Cual es el ranking de Ilia Topuria?").contains("posicion 1"));
        String respuestaAltura = respuestaIndividual("Que altura tiene Ilia?");
        assertTrue(respuestaAltura.contains("170 cm"), respuestaAltura);
        assertTrue(respuestaIndividual("Que alcance tiene Ilia?").contains("175 cm"));
        assertTrue(respuestaIndividual("Cuando nacio Ilia?").contains("1997-01-21"));
        assertTrue(respuestaIndividual("Cual es la categoria de Ilia?").contains("Featherweight"));
        assertTrue(respuestaIndividual("Que guardia usa Ilia?").contains("Orthodox"));
        assertTrue(respuestaIndividual("Ilia es campeon?").contains("campeon actual"));
        assertTrue(respuestaIndividual("Cual es el estilo de Ilia?").contains("Grappler/Striker"));
    }

    @Test
    void informaLosCamposIndividualesQueNoEstanDisponibles() {
        Luchador incompleto = Luchador.builder()
                .idDocumento("desconocido")
                .nombre("Luchador Desconocido")
                .build();
        when(repositorio.buscarTodos()).thenReturn(List.of(incompleto));

        assertTrue(respuestaIndividual("Cual es el record de Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Cuantas victorias tiene Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Cual es el ranking de Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Que altura tiene Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Que alcance tiene Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Cuando nacio Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Cual es la nacionalidad de Luchador Desconocido?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Luchador Desconocido es campeon?").startsWith("No hay"));
    }

    @Test
    void formateaConteosVaciosYRegistrosConSoloDerrotas() {
        when(repositorio.buscarTodos()).thenReturn(List.of());

        assertTrue(servicio.ejecutarConsultaEstructurada("Cuantos luchadores hay")
                .contains("0 peleador(es)"));
        when(repositorio.buscarTodos()).thenReturn(List.of(Luchador.builder()
                .idDocumento("solo-derrotas")
                .nombre("Solo Derrotas")
                .derrotasTotales(2)
                .build()));
        assertTrue(servicio.ejecutarConsultaEstructurada("Dame la lista")
                .contains("null-2"));
    }

    @Test
    void reconoceLasVariantesDeConteoTotal() {
        when(repositorio.buscarTodos()).thenReturn(List.of());

        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "numero de peleadores").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "numero de luchadores").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "total de peleadores").interpretada());
        assertTrue(servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "total de luchadores").interpretada());
    }

    @Test
    void omiteIdsVaciosYUsaClavesAlternativasParaEliminarDuplicados() {
        Luchador conIdInterno = Luchador.builder()
                .id(10L)
                .idDocumento(" ")
                .nombre("Con ID interno")
                .build();
        Luchador porNombre = Luchador.builder()
                .nombre("Sin identificadores")
                .build();
        when(repositorio.buscarPorCategoriaPeso("Flyweight"))
                .thenReturn(List.of(conIdInterno, conIdInterno, porNombre));

        ResultadoConsultaEstructurada resultado = servicio.ejecutarConsultaEstructuradaConCoincidencias(
                "Lista peso mosca");

        assertTrue(resultado.idsDocumentos().isEmpty());
        assertTrue(resultado.respuesta().contains("2 peleador(es)"));
    }

    @Test
    void aceptaPreguntaNulaYCamposIndividualesSinValor() {
        assertFalse(servicio.ejecutarConsultaEstructuradaConCoincidencias(null).interpretada());

        Luchador incompleto = Luchador.builder()
                .idDocumento("incompleto")
                .nombre("Max Holloway")
                .poseeTitulo(false)
                .estiloPelea(" ")
                .build();
        when(repositorio.buscarTodos()).thenReturn(List.of(incompleto));

        assertTrue(respuestaIndividual("Cual es la categoria de Holloway?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Cual es el estilo de Holloway?").startsWith("No hay"));
        assertTrue(respuestaIndividual("Holloway es campeon?").contains("no figura como campeon"));
    }

    private String respuestaIndividual(String pregunta) {
        return servicio.ejecutarConsultaEstructuradaConCoincidencias(pregunta).respuesta();
    }

    private Luchador luchador(String idDocumento, String nombre, int victorias) {
        return Luchador.builder()
                .idDocumento(idDocumento)
                .nombre(nombre)
                .victoriasTotales(victorias)
                .derrotasTotales(0)
                .empatesTotales(0)
                .build();
    }
}
