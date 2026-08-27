package com.rag.aplicacion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.dominio.CriterioPerfilLuchador;
import com.rag.dominio.Luchador;
import com.rag.repositorio.RepositorioLuchadores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioExtraccionMetadatos {

    @Mock
    private RepositorioLuchadores repositorio;
    @Mock
    private ModeloLenguaje modeloLenguaje;
    @Mock
    private NormalizadorMetadatosLuchador normalizador;

    private ServicioExtraccionMetadatos servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioExtraccionMetadatos(
                new ObjectMapper(),
                repositorio,
                modeloLenguaje,
                normalizador,
                new CriterioPerfilLuchador(),
                new ExtractorNombreLuchador());
        lenient().when(normalizador.normalizar(any(Luchador.class), anyString()))
                .thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    @Test
    void creaUnPerfilNuevoConTodosLosTiposAdmitidos() throws Exception {
        responder("""
                {
                  "nombre":"Ilia Topuria",
                  "apodo":"El Matador",
                  "fechaNacimiento":"1997-07-21",
                  "nacionalidad":"Georgia",
                  "categoriaPeso":"Featherweight",
                  "guardia":"Orthodox",
                  "altura":"170 cm",
                  "alcance":175,
                  "victoriasTotales":"16",
                  "derrotasTotales":0,
                  "empatesTotales":null,
                  "victoriasKo":6,
                  "victoriasSumision":4,
                  "victoriasDecision":6,
                  "estiloPelea":"Grappler/Striker",
                  "debutUfc":"2020-10-10",
                  "posicionRanking":1,
                  "poseeTitulo":"true",
                  "notas":"Perfil técnico"
                }
                """);
        when(repositorio.buscarPorIdDocumento("ilia"))
                .thenReturn(Optional.empty());

        servicio.extraerYGuardarMetadatosLuchador("ilia", "Perfil completo");

        ArgumentCaptor<Luchador> captor = ArgumentCaptor.forClass(Luchador.class);
        verify(repositorio).guardar(captor.capture());
        Luchador guardado = captor.getValue();
        assertEquals("Ilia Topuria", guardado.nombre());
        assertEquals(LocalDate.of(1997, 7, 21), guardado.fechaNacimiento());
        assertEquals(170, guardado.altura());
        assertEquals(175, guardado.alcance());
        assertEquals(16, guardado.victoriasTotales());
        assertNull(guardado.empatesTotales());
        assertTrue(guardado.poseeTitulo());
    }

    @Test
    void actualizaElPerfilConservandoSuIdentificador() throws Exception {
        responder(perfilMinimo("Merab Dvalishvili"));
        Luchador existente = Luchador.builder()
                .id(41L)
                .idDocumento("merab")
                .nombre("Anterior")
                .build();
        when(repositorio.buscarPorIdDocumento("merab"))
                .thenReturn(Optional.of(existente));

        servicio.extraerYGuardarMetadatosLuchador(
                "merab",
                "Merab Dvalishvili – Perfil técnico y competitivo");

        ArgumentCaptor<Luchador> captor = ArgumentCaptor.forClass(Luchador.class);
        verify(repositorio).guardar(captor.capture());
        assertEquals(41L, captor.getValue().id());
        assertEquals("Merab Dvalishvili", captor.getValue().nombre());
    }

    @Test
    void unaRecargaNoDegradaLosMetadatosExistentes() throws Exception {
        responder("""
                {
                  "nombre":"cuya identidad competitiva",
                  "nacionalidad":"Georgia",
                  "categoriaPeso":"Featherweight",
                  "fechaNacimiento":null,
                  "estiloPelea":null,
                  "notas":null
                }
                """);
        Luchador existente = Luchador.builder()
                .id(7L)
                .idDocumento("ilia")
                .nombre("cuya identidad competitiva")
                .fechaNacimiento(LocalDate.of(1997, 7, 21))
                .nacionalidad("Georgia")
                .categoriaPeso("Featherweight")
                .estiloPelea("Grappler/Striker/Wrestler")
                .notas("Presión constante y boxeo técnico")
                .build();
        when(repositorio.buscarPorIdDocumento("ilia"))
                .thenReturn(Optional.of(existente));

        servicio.extraerYGuardarMetadatosLuchador(
                "ilia",
                "Ilia Topuria – Perfil técnico y competitivo\nNacionalidad: Georgia\nCategoría: Featherweight");

        ArgumentCaptor<Luchador> captor = ArgumentCaptor.forClass(Luchador.class);
        verify(repositorio).guardar(captor.capture());
        Luchador guardado = captor.getValue();
        assertEquals(7L, guardado.id());
        assertEquals("Ilia Topuria", guardado.nombre());
        assertEquals(LocalDate.of(1997, 7, 21), guardado.fechaNacimiento());
        assertEquals("Grappler/Striker/Wrestler", guardado.descripcionEstilosPelea());
        assertEquals("Presión constante y boxeo técnico", guardado.notas());
    }

    @Test
    void priorizaElNombreDelEncabezadoSobreUnaFraseDevueltaPorElModelo() throws Exception {
        responder("""
                {
                  "nombre":"cuya identidad competitiva",
                  "categoriaPeso":"Featherweight",
                  "estiloPelea":"Striker"
                }
                """);
        when(repositorio.buscarPorIdDocumento("ilia-nuevo"))
                .thenReturn(Optional.empty());

        servicio.extraerYGuardarMetadatosLuchador(
                "ilia-nuevo",
                "Ilia Topuria – Perfil técnico y competitivo");

        ArgumentCaptor<Luchador> captor = ArgumentCaptor.forClass(Luchador.class);
        verify(repositorio).guardar(captor.capture());
        assertEquals("Ilia Topuria", captor.getValue().nombre());
    }

    @Test
    void noGuardaUnaExtraccionInsuficiente() throws Exception {
        responder("{\"nombre\":\"Nombre aislado\"}");

        servicio.extraerYGuardarMetadatosLuchador("aislado", "Texto sin datos");

        verify(repositorio, never()).guardar(any());
    }

    @Test
    void recuperaElNombreDesdeElTexto() throws Exception {
        responder("""
                {"nombre":null,"categoriaPeso":"Featherweight","estiloPelea":"Striker"}
                """);
        when(repositorio.buscarPorIdDocumento("max"))
                .thenReturn(Optional.empty());

        servicio.extraerYGuardarMetadatosLuchador(
                "max",
                "Nombre: Max Holloway. Perfil competitivo.");

        ArgumentCaptor<Luchador> captor = ArgumentCaptor.forClass(Luchador.class);
        verify(repositorio).guardar(captor.capture());
        assertEquals("Max Holloway", captor.getValue().nombre());
    }

    @Test
    void descartaValoresConFormatosNoAdmitidos() throws Exception {
        responder("""
                {
                  "nombre":"Prueba Formatos",
                  "categoriaPeso":"Welterweight",
                  "estiloPelea":"Wrestler",
                  "fechaNacimiento":"fecha-invalida",
                  "debutUfc":"tambien-invalida",
                  "altura":"alta",
                  "alcance":180.5,
                  "poseeTitulo":"quizas",
                  "notas":"n/a"
                }
                """);
        when(repositorio.buscarPorIdDocumento("formatos"))
                .thenReturn(Optional.empty());

        servicio.extraerYGuardarMetadatosLuchador("formatos", "Perfil");

        ArgumentCaptor<Luchador> captor = ArgumentCaptor.forClass(Luchador.class);
        verify(repositorio).guardar(captor.capture());
        Luchador guardado = captor.getValue();
        assertNull(guardado.fechaNacimiento());
        assertNull(guardado.debutUfc());
        assertNull(guardado.altura());
        assertNull(guardado.alcance());
        assertNull(guardado.poseeTitulo());
        assertNull(guardado.notas());
    }

    @Test
    void manejaJsonMalformadoSinInterrumpirLaIngesta() throws Exception {
        responder("esto no es json");

        servicio.extraerYGuardarMetadatosLuchador(
                "archivo-profile",
                "Texto general");

        verify(repositorio, never()).guardar(any());
    }

    @Test
    void manejaElFalloDelModeloSinGuardar() throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenThrow(new IllegalStateException("sin modelo"));

        servicio.extraerYGuardarMetadatosLuchador("fallo", "Texto");

        verify(repositorio, never()).guardar(any());
    }

    private void responder(String json) throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(json));
    }

    private String perfilMinimo(String nombre) {
        return """
                {"nombre":"%s","categoriaPeso":"Bantamweight","estiloPelea":"Wrestler"}
                """.formatted(nombre);
    }
}
