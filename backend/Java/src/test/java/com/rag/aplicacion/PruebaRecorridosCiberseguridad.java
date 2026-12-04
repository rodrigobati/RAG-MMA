package com.rag.aplicacion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.*;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.infraestructura.CatalogoCveSql;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.nvd.FuenteNvd;
import com.rag.presentacion.ControladorRag;
import com.rag.error.ManejadorGlobalExcepciones;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Recorrido local con SQL real; NVD, vectores, Qdrant y LLM se sustituyen explícitamente. */
class PruebaRecorridosCiberseguridad {
    @ParameterizedTest
    @CsvSource({
            "SEMANTICA,VECTORIAL", "SEMANTICA,LEXICA", "SEMANTICA,HIBRIDA",
            "ESTRUCTURADA,VECTORIAL", "ESTRUCTURADA,LEXICA", "ESTRUCTURADA,HIBRIDA",
            "ESTRUCTURADA_SEMANTICA,VECTORIAL", "ESTRUCTURADA_SEMANTICA,LEXICA", "ESTRUCTURADA_SEMANTICA,HIBRIDA"
    })
    void apiResuelveLosTresTiposConLosTresModos(TipoConsulta tipo, ModoRecuperacion modo) throws Exception {
        var json = new ObjectMapper();
        var http = mock(ClienteHttp.class);
        try (var entrada = getClass().getResourceAsStream("/nvd/registro-sintetico.json")) {
            when(http.obtenerJson(anyString(), eq(com.fasterxml.jackson.databind.JsonNode.class)))
                    .thenReturn(json.readTree(new String(entrada.readAllBytes(), StandardCharsets.UTF_8)));
        }
        var fuente = new FuenteNvd(http, "https://example.invalid/nvd");
        var catalogo = new CatalogoCveSql("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "ciber");
        var almacen = mock(AlmacenDocumental.class);
        var vectores = mock(GeneradorVectores.class);
        when(vectores.generarVectores(anyList())).thenAnswer(invocacion ->
                ((List<?>) invocacion.getArgument(0)).stream().map(ignorado -> new float[]{1, 0}).toList());
        var ingesta = new ServicioIngesta(vectores, almacen, new ParametrosIngesta(8, 600, 50), catalogo);
        String id = new ServicioIncorporacionDocumentos(fuente, ingesta).incorporar("CVE-2026-12345").orElseThrow();
        catalogo.guardar(new FichaCve("fuera-del-filtro", "https://example.invalid/anterior",
                new DatosCve("CVE-2020-12345", LocalDateTime.parse("2020-01-01T00:00:00"), null)));
        clearInvocations(almacen, vectores);

        var modelo = mock(ModeloLenguaje.class);
        if (tipo != TipoConsulta.ESTRUCTURADA) {
            var fragmento = new FragmentoRecuperado("punto", id, "https://nvd.nist.gov/vuln/detail/CVE-2026-12345",
                    null, 1, 0, 20, 0.9, "Descripción sintética del registro de prueba.");
            when(modelo.generarRespuesta(anyString())).thenReturn(new RespuestaGenerada("Descripción sintética. [C1]"));
            if (modo != ModoRecuperacion.LEXICA) {
                when(vectores.generarVector(anyString())).thenReturn(new float[]{1, 0});
                when(almacen.buscar(any(float[].class), anyInt(), anyList())).thenReturn(List.of(fragmento));
            }
            if (modo != ModoRecuperacion.VECTORIAL) {
                when(almacen.buscarLexico(anyString(), anyInt(), anyList())).thenReturn(List.of(fragmento));
            }
        }
        var recuperacion = new ServicioRecuperacionDocumental(vectores, almacen, ModoRecuperacion.VECTORIAL,
                TipoPuntuacion.SIMILITUD_COSENO, 30, 30, 60);
        var documental = new ServicioConsultaDocumental(recuperacion, modelo, new ValidadorRespuestaDocumental());
        var interprete = new InterpreteConsultasCve();
        var orquestador = new OrquestadorConsultas(new ServicioClasificacionConsultas(interprete), documental,
                new ServicioConsultasEstructuradas(interprete, catalogo),
                new ServicioAlcanceDocumental(interprete, catalogo, almacen));
        var mvc = MockMvcBuilders.standaloneSetup(new ControladorRag(ingesta, orquestador, almacen))
                .setControllerAdvice(new ManejadorGlobalExcepciones()).build();
        String pregunta = tipo == TipoConsulta.SEMANTICA ? "Describí la vulnerabilidad" :
                "Explicá las CVE publicadas después de 2021";
        var resultado = mvc.perform(post("/consultar").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new com.rag.dto.SolicitudConsulta(pregunta, 6, tipo, modo))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tipoConsulta").value(tipo.name()));
        if (tipo == TipoConsulta.ESTRUCTURADA) {
            resultado.andExpect(jsonPath("$.recuperacion").doesNotExist())
                    .andExpect(jsonPath("$.respuesta").value(org.hamcrest.Matchers.containsString("CVE-2026-12345")));
            verifyNoInteractions(almacen, vectores, modelo);
        } else {
            resultado.andExpect(jsonPath("$.recuperacion.modo").value(modo.name()))
                    .andExpect(jsonPath("$.citas[0].id_documento").value(id));
            List<String> ids = tipo == TipoConsulta.SEMANTICA ? List.of() : List.of(id);
            if (modo != ModoRecuperacion.LEXICA) {
                verify(almacen).buscar(any(float[].class), eq(modo == ModoRecuperacion.HIBRIDA ? 30 : 6), eq(ids));
            } else {
                verifyNoInteractions(vectores);
            }
            if (modo != ModoRecuperacion.VECTORIAL) {
                verify(almacen).buscarLexico(eq(pregunta), eq(modo == ModoRecuperacion.HIBRIDA ? 30 : 6), eq(ids));
            }
        }
    }

    @Test
    void consultaCombinadaAceptaLaPreguntaSobreSoftwareYConservaElFiltroTemporal() throws Exception {
        var interprete = new InterpreteConsultasCve();
        var catalogo = new CatalogoCveSql("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "ciber");
        catalogo.guardar(new FichaCve("apache", "https://example.invalid/apache",
                new DatosCve("CVE-2021-44224", LocalDateTime.parse("2021-12-20T12:15:07"), null)));
        catalogo.guardar(new FichaCve("xz", "https://example.invalid/xz",
                new DatosCve("CVE-2024-3094", LocalDateTime.parse("2024-03-29T17:15:21"), null)));
        var documental = mock(ServicioConsultaDocumental.class);
        String pregunta = "De las CVE publicadas antes de 2022, explicá en qué consiste la vulnerabilidad y qué software afecta.";
        when(documental.consultar(pregunta, 6, AlcanceDocumental.soloDocumentos(List.of("apache")),
                ModoRecuperacion.HIBRIDA)).thenReturn(new com.rag.dto.RespuestaConsulta(
                        "Explicación de prueba", List.of(), new com.rag.dto.RecuperacionConsulta(ModoRecuperacion.HIBRIDA, false)));
        var orquestador = new OrquestadorConsultas(new ServicioClasificacionConsultas(interprete), documental,
                new ServicioConsultasEstructuradas(interprete, catalogo),
                new ServicioAlcanceDocumental(interprete, catalogo,
                        mock(com.rag.aplicacion.puerto.AlmacenDocumental.class)));
        var mvc = MockMvcBuilders.standaloneSetup(new ControladorRag(mock(ServicioIngesta.class), orquestador,
                mock(AlmacenDocumental.class))).setControllerAdvice(new ManejadorGlobalExcepciones()).build();
        var json = new ObjectMapper();
        mvc.perform(post("/consultar").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new com.rag.dto.SolicitudConsulta(
                                pregunta, 6, null, ModoRecuperacion.HIBRIDA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoConsulta").value("ESTRUCTURADA_SEMANTICA"))
                .andExpect(jsonPath("$.recuperacion.modo").value("HIBRIDA"));
        verify(documental).consultar(pregunta, 6, AlcanceDocumental.soloDocumentos(List.of("apache")),
                ModoRecuperacion.HIBRIDA);

        clearInvocations(documental);
        String conFiltroSoftware = "De las CVE que afectan a Apache publicadas antes de 2022, explicá qué software afectan.";
        mvc.perform(post("/consultar").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new com.rag.dto.SolicitudConsulta(
                                conFiltroSoftware, 6, null, ModoRecuperacion.HIBRIDA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recuperacion").doesNotExist())
                .andExpect(jsonPath("$.respuesta").value(org.hamcrest.Matchers.startsWith("No se pudo interpretar")));
        verifyNoInteractions(documental);
    }

    @Test
    void noPublicaDatosCveSiLaIngestaFallaYRetiraLaFichaAnterior() throws Exception {
        var catalogo = mock(com.rag.aplicacion.puerto.CatalogoCve.class);
        var almacen = mock(AlmacenDocumental.class);
        var vectores = mock(GeneradorVectores.class);
        when(vectores.generarVectores(anyList())).thenThrow(new IllegalStateException("fallo de vectores"));
        var documento = new DocumentoFuente("CVE-2026-12345", "documento", "https://example.invalid",
                new DatosCve("CVE-2026-12345", null, null));
        assertThrows(IllegalStateException.class, () -> new ServicioIngesta(vectores, almacen,
                new ParametrosIngesta(8, 600, 50), catalogo).ingerirDocumento(documento));
        verify(catalogo).eliminarPorDocumento(anyString());
        verify(catalogo, never()).guardar(any());
        assertThrows(IllegalArgumentException.class, () -> new DocumentoFuente("CVE-2020-12345", "texto",
                "https://example.invalid", new DatosCve("CVE-2026-12345", null, null)));
    }
}
