package com.rag.presentacion;

import com.rag.aplicacion.ServicioIncorporacionDocumentos;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.error.ManejadorGlobalExcepciones;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PruebaControladorFuentes {
    @Test
    void incorporaYDistingueAusenciaFalloYEntradaInvalida() throws Exception {
        var servicio = mock(ServicioIncorporacionDocumentos.class);
        var mvc = MockMvcBuilders.standaloneSetup(new ControladorFuentes(servicio))
                .setControllerAdvice(new ManejadorGlobalExcepciones()).build();
        when(servicio.incorporar("CVE-2026-12345")).thenReturn(Optional.of("doc"), Optional.empty())
                .thenThrow(new ExcepcionServicioExterno("NVD", "no disponible"));
        String solicitud = "{\"identificador\":\"CVE-2026-12345\"}";
        mvc.perform(post("/incorporar-cve").contentType(MediaType.APPLICATION_JSON).content(solicitud))
                .andExpect(status().isOk()).andExpect(jsonPath("$.idDocumento").value("doc"));
        mvc.perform(post("/incorporar-cve").contentType(MediaType.APPLICATION_JSON).content(solicitud))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
        mvc.perform(post("/incorporar-cve").contentType(MediaType.APPLICATION_JSON).content(solicitud))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.codigo").value("DEPENDENCIA_NO_DISPONIBLE"));
        for (String entrada : new String[]{"{}", "{\"identificador\":\"otro\"}", "{\"identificador\":\"\"}"}) {
            mvc.perform(post("/incorporar-cve").contentType(MediaType.APPLICATION_JSON).content(entrada))
                    .andExpect(status().isBadRequest());
        }
    }
}
