package com.rag.presentacion;

import com.rag.aplicacion.ServicioIncorporacionDocumentos;
import com.rag.dto.SolicitudIncorporacionCve;
import com.rag.error.ExcepcionRecursoNoEncontrado;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class ControladorFuentes {
    private ServicioIncorporacionDocumentos incorporacion;

    public ControladorFuentes(ServicioIncorporacionDocumentos incorporacion) {
        this.incorporacion = incorporacion;
    }

    @PostMapping("/incorporar-cve")
    public Map<String, String> incorporar(@Valid @RequestBody SolicitudIncorporacionCve solicitud) throws Exception {
        String id = incorporacion.incorporar(solicitud.identificador())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("NVD no contiene la CVE solicitada"));
        return Map.of("estado", "ok", "idDocumento", id,
                "mensaje", "CVE incorporada al catálogo y al RAG: " + solicitud.identificador());
    }
}
