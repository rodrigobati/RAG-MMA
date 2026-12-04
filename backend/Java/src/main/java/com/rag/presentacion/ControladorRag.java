package com.rag.presentacion;

import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.dto.RespuestaConsulta;
import com.rag.dto.SolicitudConsulta;
import com.rag.aplicacion.OrquestadorConsultas;
import com.rag.aplicacion.ServicioIngesta;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ControladorRag {
    private static final String DOMINIO = "CIBERSEGURIDAD";
    private static final String TIPO_DOCUMENTO = "Documento de ciberseguridad en PDF";

    private final ServicioIngesta servicioIngesta;
    private final OrquestadorConsultas orquestadorConsultas;
    private final AlmacenDocumental almacenDocumental;

    @GetMapping("/informacion")
    public Map<String, Object> obtenerInformacion() {
        return Map.of(
                "sistema", "RAG de ciberseguridad",
                "dominio", DOMINIO,
                "tipoDocumentoAceptado", TIPO_DOCUMENTO);
    }

    @PostMapping("/inicializar")
    public String inicializar() throws Exception {
        System.out.println("\n======================================");
        System.out.println("=== INICIALIZANDO ALMACÉN DOCUMENTAL ===");
        System.out.println("======================================");
        almacenDocumental.inicializar();
        System.out.println("======================================\n");
        return "ok";
    }

    @PostMapping("/ingerir-pdf")
    public String ingerirPdf(
            @RequestParam String rutaArchivo,
            @RequestParam String idDocumento) throws Exception {
        System.out.println("\n======================================");
        System.out.println("=== INICIANDO INGESTA DE PDF ===");
        System.out.println("======================================");
        System.out.println("Archivo: " + rutaArchivo);
        System.out.println("ID del documento: " + idDocumento);
        servicioIngesta.ingerirPdf(Path.of(rutaArchivo), idDocumento);
        System.out.println("\n======================================");
        System.out.println("=== INGESTA EXITOSA ===");
        System.out.println("======================================\n");
        return "Documento ingerido: " + idDocumento;
    }

    @PostMapping("/subir-pdf")
    public ResponseEntity<Map<String, Object>> subirPdf(
            @RequestParam("archivo") MultipartFile archivo,
            @RequestParam String idDocumento) throws Exception {
        Map<String, Object> respuesta = new HashMap<>();

        System.out.println("\n======================================");
        System.out.println("=== SUBIENDO E INGIRIENDO PDF ===");
        System.out.println("======================================");
        System.out.println("Nombre del archivo: " + archivo.getOriginalFilename());
        System.out.println("ID del documento: " + idDocumento);

        if (archivo.isEmpty()) {
            throw new IllegalArgumentException(
                    "Debe proporcionar un documento PDF");
        }

        idDocumento = validarIdDocumento(idDocumento);

        String nombreArchivo = archivo.getOriginalFilename() != null
                ? archivo.getOriginalFilename().toLowerCase()
                : "";
        if (!nombreArchivo.endsWith(".pdf")
                && (archivo.getContentType() == null || !archivo.getContentType().contains("pdf"))) {
            throw new IllegalArgumentException(
                    "El archivo debe ser un documento PDF");
        }

        Path temporal = Files.createTempFile("carga-", ".pdf");
        try {
            try (InputStream entrada = archivo.getInputStream()) {
                Files.copy(entrada, temporal, StandardCopyOption.REPLACE_EXISTING);
            }

            System.out.println("Archivo guardado temporalmente en: " + temporal);
            servicioIngesta.ingerirPdf(temporal, idDocumento, archivo.getOriginalFilename());

            System.out.println("\n======================================");
            System.out.println("=== SUBIDA E INGESTA EXITOSA ===");
            System.out.println("======================================\n");

            respuesta.put("estado", "ok");
            respuesta.put("mensaje", "Documento ingerido correctamente: " + idDocumento);
            respuesta.put("dominio", DOMINIO);
            respuesta.put("tipoDocumento", TIPO_DOCUMENTO);
            respuesta.put("idDocumento", idDocumento);
            return ResponseEntity.ok(respuesta);
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    @PostMapping("/consultar")
    public RespuestaConsulta consultar(@Valid @RequestBody SolicitudConsulta solicitud) throws Exception {
        int cantidadResultados = solicitud.k() != null ? solicitud.k() : 30;
        System.out.println("\n======================================");
        System.out.println("=== PREGUNTA RECIBIDA ===");
        System.out.println("======================================");
        System.out.println("Pregunta: " + solicitud.pregunta());
        System.out.println("K: " + cantidadResultados);
        RespuestaConsulta respuesta = solicitud.tipoConsulta() == null && solicitud.modoRecuperacion() == null
                ? orquestadorConsultas.procesarConsulta(
                solicitud.pregunta(),
                cantidadResultados)
                : orquestadorConsultas.procesarConsulta(solicitud.pregunta(), cantidadResultados,
                        solicitud.tipoConsulta(), solicitud.modoRecuperacion());

        System.out.println("\n======================================");
        System.out.println("=== RESPUESTA GENERADA ===");
        System.out.println("======================================\n");
        return respuesta;
    }

    private String validarIdDocumento(String idDocumento) {
        if (idDocumento == null || idDocumento.isBlank()) {
            throw new IllegalArgumentException(
                    "Debe proporcionar un idDocumento para el documento");
        }

        String normalizado = idDocumento.trim();
        if (normalizado.length() > 100) {
            throw new IllegalArgumentException(
                    "El idDocumento no puede superar los 100 caracteres");
        }
        return normalizado;
    }
}
