package com.rag.presentacion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.dto.RecuperacionConsulta;
import com.rag.dto.RespuestaConsulta;
import com.rag.dominio.Luchador;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.error.ManejadorGlobalExcepciones;
import com.rag.repositorio.RepositorioLuchadores;
import com.rag.aplicacion.OrquestadorConsultas;
import com.rag.aplicacion.ServicioIngesta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PruebaControladorRag {

    @Mock
    private ServicioIngesta servicioIngesta;
    @Mock
    private OrquestadorConsultas orquestadorConsultas;
    @Mock
    private RepositorioLuchadores repositorioLuchadores;
    @Mock
    private AlmacenDocumental almacenDocumental;

    private MockMvc simuladorMvc;
    private ControladorRag controlador;

    @BeforeEach
    void preparar() {
        controlador = new ControladorRag(
                servicioIngesta,
                orquestadorConsultas,
                repositorioLuchadores,
                almacenDocumental);
        simuladorMvc = MockMvcBuilders.standaloneSetup(controlador)
                .setControllerAdvice(new ManejadorGlobalExcepciones())
                .build();
    }

    @Test
    void rechazaPreguntaVaciaConErrorDeValidacionUniforme() throws Exception {
        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"   \",\"k\":6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.estado").value(400))
                .andExpect(jsonPath("$.ruta").value("/consultar"));
    }

    @Test
    void rechazaKFueraDelRangoPermitido() throws Exception {
        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"Pregunta válida\",\"k\":19}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.mensaje").value("k: k no puede ser mayor a 18"));
    }

    @Test
    void rechazaJsonMalformado() throws Exception {
        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
    }

    @Test
    void usaKPredeterminadoCuandoSeOmite() throws Exception {
        when(orquestadorConsultas.procesarConsulta("Pregunta válida", 6))
                .thenReturn(new RespuestaConsulta("respuesta", List.of()));

        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"Pregunta válida\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value("respuesta"));

        verify(orquestadorConsultas).procesarConsulta("Pregunta válida", 6);
    }

    @Test
    void admiteElLimiteSuperiorDeDieciochoFragmentos() throws Exception {
        when(orquestadorConsultas.procesarConsulta("Pregunta válida", 18))
                .thenReturn(new RespuestaConsulta("respuesta", List.of()));

        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"Pregunta válida\",\"k\":18}"))
                .andExpect(status().isOk());

        verify(orquestadorConsultas).procesarConsulta("Pregunta válida", 18);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void serializaLaAbstencionConCitasVaciasYElModoEfectivo(ModoRecuperacion modo) throws Exception {
        String pregunta = "¿Qué dicen los documentos sobre la técnica de natación de Pavlovich?";
        String mensaje = "No hay información suficiente en los documentos proporcionados.";
        when(orquestadorConsultas.procesarConsulta(pregunta, 18))
                .thenReturn(new RespuestaConsulta(mensaje, List.of(), new RecuperacionConsulta(modo, false)));

        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(
                                Map.of("pregunta", pregunta, "k", 18))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value(mensaje))
                .andExpect(jsonPath("$.citas").isArray())
                .andExpect(jsonPath("$.citas").isEmpty())
                .andExpect(jsonPath("$.recuperacion.modo").value(modo.name()))
                .andExpect(jsonPath("$.recuperacion.degradada").value(false));
    }

    @Test
    void mantieneElErrorDeGeminiEnLaConsultaSinPresentarloComoAbstencion() throws Exception {
        when(orquestadorConsultas.procesarConsulta("Pregunta válida", 6))
                .thenThrow(new ExcepcionServicioExterno(
                        "Gemini", "Gemini respondió con estado HTTP 503", 503));

        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"Pregunta válida\",\"k\":6}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("DEPENDENCIA_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.mensaje").value("Gemini respondió con estado HTTP 503"))
                .andExpect(jsonPath("$.ruta").value("/consultar"))
                .andExpect(jsonPath("$.respuesta").doesNotExist());
    }

    @Test
    void serializaLuchadoresSinDependerDeMetodosGet() throws Exception {
        Luchador luchador = Luchador.builder()
                .idDocumento("ilia-profile")
                .nombre("Ilia Topuria")
                .categoriaPeso("Featherweight")
                .build();
        when(repositorioLuchadores.buscarTodos())
                .thenReturn(List.of(luchador));

        simuladorMvc.perform(get("/mcp/luchadores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idDocumento")
                        .value("ilia-profile"))
                .andExpect(jsonPath("$[0].nombre")
                        .value("Ilia Topuria"))
                .andExpect(jsonPath("$[0].categoriaPeso")
                        .value("Featherweight"));
    }

    @Test
    void devuelveContratoNoEncontradoParaLuchadorDesconocido() throws Exception {
        when(repositorioLuchadores.buscarPorIdDocumento("desconocido"))
                .thenReturn(Optional.empty());

        simuladorMvc.perform(get("/mcp/luchadores/desconocido"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.ruta").value("/mcp/luchadores/desconocido"));
    }

    @Test
    void devuelveServicioNoDisponibleCuandoQdrantFalla() throws Exception {
        doThrow(new ExcepcionServicioExterno(
                "Qdrant",
                "No se pudo contactar con Qdrant"))
                .when(almacenDocumental).inicializar();

        simuladorMvc.perform(post("/inicializar"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("DEPENDENCIA_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.mensaje").value("No se pudo contactar con Qdrant"));
    }

    @Test
    void informaElDominioYElTipoDeDocumentoAceptado() throws Exception {
        simuladorMvc.perform(get("/informacion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sistema").value("RAG de luchadores de MMA"))
                .andExpect(jsonPath("$.dominio").value("MMA"))
                .andExpect(jsonPath("$.tipoDocumentoAceptado")
                        .value("Perfil técnico o competitivo de un luchador"));
    }

    @Test
    void inicializaLaColeccionCuandoQdrantEstaDisponible() throws Exception {
        simuladorMvc.perform(post("/inicializar"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));

        verify(almacenDocumental).inicializar();
    }

    @Test
    void ingiereUnPdfDesdeUnaRutaDelServidor() throws Exception {
        simuladorMvc.perform(post("/ingerir-pdf")
                        .param("rutaArchivo", "perfiles/ilia.pdf")
                        .param("idDocumento", "ilia"))
                .andExpect(status().isOk())
                .andExpect(content().string("Perfil de MMA ingerido: ilia"));

        verify(servicioIngesta).ingerirPdf(Path.of("perfiles/ilia.pdf"), "ilia");
    }

    @Test
    void rechazaUnaCargaSinContenido() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "perfil.pdf", "application/pdf", new byte[0]);

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "ilia"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ERROR_VALIDACION"));
    }

    @Test
    void rechazaUnaCargaQueNoEsPdf() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "perfil.txt", "text/plain", "texto".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "ilia"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("El archivo debe ser un PDF con el perfil de un luchador de MMA"));
    }

    @Test
    void rechazaIdentificadoresVaciosODemasiadoLargos() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "perfil.pdf", "application/pdf", "%PDF".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("Debe proporcionar un idDocumento para el perfil del luchador"));

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "x".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("El idDocumento no puede superar los 100 caracteres"));
    }

    @Test
    void subeUnPdfNormalizaElIdentificadorYEjecutaLaIngesta() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "Topuria.PDF", "application/octet-stream", "%PDF-1.4".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "  ilia  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ok"))
                .andExpect(jsonPath("$.idDocumento").value("ilia"))
                .andExpect(jsonPath("$.dominio").value("MMA"))
                .andExpect(jsonPath("$.ruta").doesNotExist());

        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("ilia"), eq("Topuria.PDF"));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void aceptaPdfPorSuTipoDeContenidoAunqueLaExtensionSeaDistinta() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "perfil.bin", "application/pdf", "%PDF".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "ilia"))
                .andExpect(status().isOk());

        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("ilia"), eq("perfil.bin"));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void eliminaElTemporalAunqueLaIngestaFalle() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "perfil.pdf", "application/pdf", "%PDF".getBytes());
        doThrow(new IllegalStateException("fallo durante la ingesta"))
                .when(servicioIngesta)
                .ingerirPdf(any(Path.class), eq("fallo"), eq("perfil.pdf"));

        assertThrows(
                IllegalStateException.class,
                () -> controlador.subirPdf(archivo, "fallo"));

        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("fallo"), eq("perfil.pdf"));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void validaValoresNulosRecibidosDirectamente() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "perfil.pdf", "application/pdf", "%PDF".getBytes());
        assertThrows(IllegalArgumentException.class, () -> controlador.subirPdf(archivo, null));

        MultipartFile sinTipo = mock(MultipartFile.class);
        when(sinTipo.isEmpty()).thenReturn(false);
        when(sinTipo.getOriginalFilename()).thenReturn("perfil.bin");
        when(sinTipo.getContentType()).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> controlador.subirPdf(sinTipo, "ilia"));

        MultipartFile sinNombre = mock(MultipartFile.class);
        when(sinNombre.isEmpty()).thenReturn(false);
        when(sinNombre.getOriginalFilename()).thenReturn(null);
        when(sinNombre.getContentType()).thenReturn("application/pdf");
        when(sinNombre.getInputStream()).thenReturn(new ByteArrayInputStream("%PDF".getBytes()));
        controlador.subirPdf(sinNombre, "sin-nombre");
        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("sin-nombre"), eq(null));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void devuelveUnLuchadorExistente() throws Exception {
        Luchador luchador = luchador("ilia", "Ilia Topuria");
        when(repositorioLuchadores.buscarPorIdDocumento("ilia"))
                .thenReturn(Optional.of(luchador));

        simuladorMvc.perform(get("/mcp/luchadores/ilia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ilia Topuria"));
    }

    @Test
    void exponeLosFiltrosEstructuradosDeLuchadores() throws Exception {
        Luchador luchador = luchador("ilia", "Ilia Topuria");
        when(repositorioLuchadores.buscarPorNacionalidad("Georgia")).thenReturn(List.of(luchador));
        when(repositorioLuchadores.buscarPorCategoriaPeso("Featherweight")).thenReturn(List.of(luchador));
        when(repositorioLuchadores.buscarPorEstiloPelea("Grappler")).thenReturn(List.of(luchador));
        when(repositorioLuchadores.buscarConTitulo()).thenReturn(List.of(luchador));
        when(repositorioLuchadores.buscarNacidosDespuesDe(LocalDate.of(1990, 1, 1))).thenReturn(List.of(luchador));
        when(repositorioLuchadores.buscarPorNombreParcial("Topuria")).thenReturn(List.of(luchador));

        simuladorMvc.perform(get("/mcp/luchadores/nacionalidad/Georgia"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idDocumento").value("ilia"));
        simuladorMvc.perform(get("/mcp/luchadores/categoria-peso/Featherweight"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idDocumento").value("ilia"));
        simuladorMvc.perform(get("/mcp/luchadores/estilo/Grappler"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idDocumento").value("ilia"));
        simuladorMvc.perform(get("/mcp/luchadores/campeones"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idDocumento").value("ilia"));
        simuladorMvc.perform(get("/mcp/luchadores/nacidos-despues/1990"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idDocumento").value("ilia"));
        simuladorMvc.perform(get("/mcp/luchadores/buscar").param("nombre", "Topuria"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idDocumento").value("ilia"));
    }

    private Luchador luchador(String idDocumento, String nombre) {
        return Luchador.builder()
                .idDocumento(idDocumento)
                .nombre(nombre)
                .build();
    }
}
