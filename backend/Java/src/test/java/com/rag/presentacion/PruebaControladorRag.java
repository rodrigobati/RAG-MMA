package com.rag.presentacion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.dto.RecuperacionConsulta;
import com.rag.dto.RespuestaConsulta;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.error.ManejadorGlobalExcepciones;
import com.rag.aplicacion.OrquestadorConsultas;
import com.rag.aplicacion.ServicioIngesta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import java.util.List;
import java.util.Map;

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
    private AlmacenDocumental almacenDocumental;

    private MockMvc simuladorMvc;
    private ControladorRag controlador;

    @BeforeEach
    void preparar() {
        controlador = new ControladorRag(
                servicioIngesta,
                orquestadorConsultas,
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
                        .content("{\"pregunta\":\"Pregunta válida\",\"k\":31}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.mensaje").value("k: k no puede ser mayor a 30"));
    }

    @Test
    void rechazaTiposYModosDesconocidos() throws Exception {
        for (String campo : new String[]{"tipoConsulta", "modoRecuperacion"}) {
            simuladorMvc.perform(post("/consultar").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"pregunta\":\"consulta\",\"" + campo + "\":\"OTRO\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
        }
    }

    @Test
    void rechazaJsonMalformado() throws Exception {
        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"pregunta\":\"Pregunta válida\"}", "{\"pregunta\":\"Pregunta válida\",\"k\":null}"})
    void usaTreintaCuandoKSeOmiteOEsNulo(String cuerpo) throws Exception {
        when(orquestadorConsultas.procesarConsulta("Pregunta válida", 30))
                .thenReturn(new RespuestaConsulta("respuesta", List.of()));

        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value("respuesta"));

        verify(orquestadorConsultas).procesarConsulta("Pregunta válida", 30);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 6, 18, 19, 30})
    void respetaElKExplicitoDentroDelRango(int k) throws Exception {
        when(orquestadorConsultas.procesarConsulta("Pregunta válida", k))
                .thenReturn(new RespuestaConsulta("respuesta", List.of()));

        simuladorMvc.perform(post("/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(Map.of("pregunta", "Pregunta válida", "k", k))))
                .andExpect(status().isOk());

        verify(orquestadorConsultas).procesarConsulta("Pregunta válida", k);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void aplicaElPredeterminadoTambienCuandoSeEligeElModo(ModoRecuperacion modo) throws Exception {
        when(orquestadorConsultas.procesarConsulta("Pregunta válida", 30, null, modo))
                .thenReturn(new RespuestaConsulta("respuesta", List.of()));
        simuladorMvc.perform(post("/consultar").contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(
                                Map.of("pregunta", "Pregunta válida", "modoRecuperacion", modo))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.respuesta").value("respuesta"));
        verify(orquestadorConsultas).procesarConsulta("Pregunta válida", 30, null, modo);
    }

    @ParameterizedTest
    @EnumSource(ModoRecuperacion.class)
    void serializaLaAbstencionConCitasVaciasYElModoEfectivo(ModoRecuperacion modo) throws Exception {
        String pregunta = "¿Qué dicen los documentos sobre una versión no mencionada del servidor?";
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
                .andExpect(jsonPath("$.sistema").value("RAG de ciberseguridad"))
                .andExpect(jsonPath("$.dominio").value("CIBERSEGURIDAD"))
                .andExpect(jsonPath("$.tipoDocumentoAceptado")
                        .value("Documento de ciberseguridad en PDF"));
    }

    @Test
    void lasRutasRetiradasDePerfilesDevuelvenNoEncontrado() throws Exception {
        for (String ruta : List.of("/mcp/luchadores", "/mcp/luchadores/ejemplo",
                "/mcp/luchadores/nacionalidad/ejemplo", "/mcp/luchadores/categoria-peso/ejemplo",
                "/mcp/luchadores/estilo/ejemplo", "/mcp/luchadores/campeones",
                "/mcp/luchadores/nacidos-despues/1990", "/mcp/luchadores/buscar")) {
            simuladorMvc.perform(get(ruta)).andExpect(status().isNotFound());
        }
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
                        .param("rutaArchivo", "documentos/aviso.pdf")
                        .param("idDocumento", "aviso"))
                .andExpect(status().isOk())
                .andExpect(content().string("Documento ingerido: aviso"));

        verify(servicioIngesta).ingerirPdf(Path.of("documentos/aviso.pdf"), "aviso");
    }

    @Test
    void rechazaUnaCargaSinContenido() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "aviso.pdf", "application/pdf", new byte[0]);

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "aviso"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ERROR_VALIDACION"));
    }

    @Test
    void rechazaUnaCargaQueNoEsPdf() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "aviso.txt", "text/plain", "texto".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "aviso"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("El archivo debe ser un documento PDF"));
    }

    @Test
    void rechazaIdentificadoresVaciosODemasiadoLargos() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "aviso.pdf", "application/pdf", "%PDF".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("Debe proporcionar un idDocumento para el documento"));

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
                "archivo", "Aviso.PDF", "application/octet-stream", "%PDF-1.4".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "  aviso  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ok"))
                .andExpect(jsonPath("$.idDocumento").value("aviso"))
                .andExpect(jsonPath("$.dominio").value("CIBERSEGURIDAD"))
                .andExpect(jsonPath("$.ruta").doesNotExist());

        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("aviso"), eq("Aviso.PDF"));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void aceptaPdfPorSuTipoDeContenidoAunqueLaExtensionSeaDistinta() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "aviso.bin", "application/pdf", "%PDF".getBytes());

        simuladorMvc.perform(multipart("/subir-pdf")
                        .file(archivo)
                        .param("idDocumento", "aviso"))
                .andExpect(status().isOk());

        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("aviso"), eq("aviso.bin"));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void eliminaElTemporalAunqueLaIngestaFalle() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "aviso.pdf", "application/pdf", "%PDF".getBytes());
        doThrow(new IllegalStateException("fallo durante la ingesta"))
                .when(servicioIngesta)
                .ingerirPdf(any(Path.class), eq("fallo"), eq("aviso.pdf"));

        assertThrows(
                IllegalStateException.class,
                () -> controlador.subirPdf(archivo, "fallo"));

        ArgumentCaptor<Path> rutaTemporal = ArgumentCaptor.forClass(Path.class);
        verify(servicioIngesta).ingerirPdf(rutaTemporal.capture(), eq("fallo"), eq("aviso.pdf"));
        assertFalse(Files.exists(rutaTemporal.getValue()));
    }

    @Test
    void validaValoresNulosRecibidosDirectamente() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "aviso.pdf", "application/pdf", "%PDF".getBytes());
        assertThrows(IllegalArgumentException.class, () -> controlador.subirPdf(archivo, null));

        MultipartFile sinTipo = mock(MultipartFile.class);
        when(sinTipo.isEmpty()).thenReturn(false);
        when(sinTipo.getOriginalFilename()).thenReturn("aviso.bin");
        when(sinTipo.getContentType()).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> controlador.subirPdf(sinTipo, "aviso"));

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

}
