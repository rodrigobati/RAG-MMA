package com.rag.presentacion;

import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.dto.RespuestaConsulta;
import com.rag.dto.SolicitudConsulta;
import com.rag.error.ExcepcionRecursoNoEncontrado;
import com.rag.repositorio.RepositorioLuchadores;
import com.rag.aplicacion.OrquestadorConsultas;
import com.rag.aplicacion.ServicioIngesta;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ControladorRag {
    private static final String DOMINIO = "MMA";
    private static final String TIPO_DOCUMENTO = "Perfil técnico o competitivo de un luchador";

    private final ServicioIngesta servicioIngesta;
    private final OrquestadorConsultas orquestadorConsultas;
    private final RepositorioLuchadores repositorioLuchadores;
    private final AlmacenDocumental almacenDocumental;

    @GetMapping("/informacion")
    public Map<String, Object> obtenerInformacion() {
        return Map.of(
                "sistema", "RAG de luchadores de MMA",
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
        return "Perfil de MMA ingerido: " + idDocumento;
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
                    "Debe proporcionar un PDF con el perfil de un luchador de MMA");
        }

        idDocumento = validarIdDocumento(idDocumento);

        String nombreArchivo = archivo.getOriginalFilename() != null
                ? archivo.getOriginalFilename().toLowerCase()
                : "";
        if (!nombreArchivo.endsWith(".pdf")
                && (archivo.getContentType() == null || !archivo.getContentType().contains("pdf"))) {
            throw new IllegalArgumentException(
                    "El archivo debe ser un PDF con el perfil de un luchador de MMA");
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
            respuesta.put("mensaje", "Perfil de MMA ingerido correctamente: " + idDocumento);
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
        System.out.println("\n======================================");
        System.out.println("=== PREGUNTA RECIBIDA ===");
        System.out.println("======================================");
        System.out.println("Pregunta: " + solicitud.pregunta());
        System.out.println("K: " + (solicitud.k() != null ? solicitud.k() : 6));

        int cantidadResultados = solicitud.k() != null ? solicitud.k() : 6;
        RespuestaConsulta respuesta = orquestadorConsultas.procesarConsulta(
                solicitud.pregunta(),
                cantidadResultados);

        System.out.println("\n======================================");
        System.out.println("=== RESPUESTA GENERADA ===");
        System.out.println("======================================\n");
        return respuesta;
    }

    @GetMapping("/mcp/luchadores")
    public ResponseEntity<?> obtenerTodosLosLuchadores() {
        return ResponseEntity.ok(repositorioLuchadores.buscarTodos());
    }

    @GetMapping("/mcp/luchadores/{idDocumento}")
    public ResponseEntity<?> obtenerLuchadorPorIdDocumento(@PathVariable String idDocumento) {
        return repositorioLuchadores.buscarPorIdDocumento(idDocumento)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "No existe un luchador con idDocumento: " + idDocumento));
    }

    @GetMapping("/mcp/luchadores/nacionalidad/{nacionalidad}")
    public ResponseEntity<?> obtenerLuchadoresPorNacionalidad(@PathVariable String nacionalidad) {
        return ResponseEntity.ok(repositorioLuchadores.buscarPorNacionalidad(nacionalidad));
    }

    @GetMapping("/mcp/luchadores/categoria-peso/{categoriaPeso}")
    public ResponseEntity<?> obtenerLuchadoresPorCategoriaPeso(@PathVariable String categoriaPeso) {
        return ResponseEntity.ok(repositorioLuchadores.buscarPorCategoriaPeso(categoriaPeso));
    }

    @GetMapping("/mcp/luchadores/estilo/{estilo}")
    public ResponseEntity<?> obtenerLuchadoresPorEstilo(@PathVariable String estilo) {
        return ResponseEntity.ok(repositorioLuchadores.buscarPorEstiloPelea(estilo));
    }

    @GetMapping("/mcp/luchadores/campeones")
    public ResponseEntity<?> obtenerCampeones() {
        return ResponseEntity.ok(repositorioLuchadores.buscarConTitulo());
    }

    @GetMapping("/mcp/luchadores/nacidos-despues/{anio}")
    public ResponseEntity<?> obtenerLuchadoresNacidosDespues(@PathVariable int anio) {
        return ResponseEntity.ok(
                repositorioLuchadores.buscarNacidosDespuesDe(LocalDate.of(anio, 1, 1)));
    }

    @GetMapping("/mcp/luchadores/buscar")
    public ResponseEntity<?> buscarLuchadores(@RequestParam String nombre) {
        return ResponseEntity.ok(repositorioLuchadores.buscarPorNombreParcial(nombre));
    }

    private String validarIdDocumento(String idDocumento) {
        if (idDocumento == null || idDocumento.isBlank()) {
            throw new IllegalArgumentException(
                    "Debe proporcionar un idDocumento para el perfil del luchador");
        }

        String normalizado = idDocumento.trim();
        if (normalizado.length() > 100) {
            throw new IllegalArgumentException(
                    "El idDocumento no puede superar los 100 caracteres");
        }
        return normalizado;
    }
}
