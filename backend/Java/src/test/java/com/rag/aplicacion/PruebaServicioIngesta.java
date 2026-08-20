package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.infraestructura.ClienteQdrant;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioIngesta {

    private static final ParametrosIngesta PARAMETROS =
            new ParametrosIngesta(8, 600, 50);

    @Mock
    private GeneradorVectores generadorVectores;
    @Mock
    private ClienteQdrant clienteQdrant;
    @Mock
    private ServicioExtraccionMetadatos servicioExtraccionMetadatos;

    @TempDir
    Path tempDir;

    @Test
    void fragmentacionConservaSolapamientoYTerminaAlFinalDelDocumento() {
        assertEquals(
                List.of("abcd", "defg", "ghij"),
                ServicioIngesta.fragmentar("abcdefghij", 4, 1));
    }

    @Test
    void fragmentacionRechazaConfiguracionInvalida() {
        assertThrows(IllegalArgumentException.class, () -> ServicioIngesta.fragmentar("texto", 0, 0));
        assertThrows(IllegalArgumentException.class, () -> ServicioIngesta.fragmentar("texto", 4, 4));
        assertThrows(IllegalArgumentException.class, () -> ServicioIngesta.fragmentar("texto", 4, -1));
    }

    @Test
    @SuppressWarnings("unchecked")
    void ingestaRepetidaReemplazaDocumentoYConservaUbicaciones() throws Exception {
        Path pdf = crearPdf("Ilia Topuria tiene boxeo tecnico y grappling ofensivo.");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                clienteQdrant,
                servicioExtraccionMetadatos,
                PARAMETROS);
        when(generadorVectores.generarVectores(anyList())).thenAnswer(invocation -> {
            List<String> textos = invocation.getArgument(0);
            return textos.stream().map(texto -> new float[] { 0.1f, 0.2f, 0.3f }).toList();
        });
        List<List<Map<String, Object>>> instantaneasCargasUtiles = new ArrayList<>();
        doAnswer(invocation -> {
            List<Map<String, Object>> cargasUtiles = invocation.getArgument(1);
            instantaneasCargasUtiles.add(List.copyOf(cargasUtiles));
            return null;
        }).when(clienteQdrant).insertarOActualizar(anyList(), anyList());

        servicio.ingerirPdf(pdf, "ilia-profile", "C:\\profiles\\ilia.pdf");
        servicio.ingerirPdf(pdf, "ilia-profile", "C:\\profiles\\ilia.pdf");

        verify(clienteQdrant, times(2)).eliminarPorIdDocumento("ilia-profile");
        verify(servicioExtraccionMetadatos, times(2))
                .extraerYGuardarMetadatosLuchador(eq("ilia-profile"), org.mockito.ArgumentMatchers.anyString());
        assertEquals(2, instantaneasCargasUtiles.size());
        assertEquals(instantaneasCargasUtiles.get(0), instantaneasCargasUtiles.get(1));
        assertEquals("ilia.pdf", instantaneasCargasUtiles.get(0).get(0).get("source_name"));
        assertEquals(1, instantaneasCargasUtiles.get(0).get(0).get("page"));
        assertEquals(1, instantaneasCargasUtiles.get(0).get(0).get("chunk_index"));
    }

    @Test
    void ingestaRechazaIdDocumentoVacioAntesDeLeerArchivo() {
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                clienteQdrant,
                servicioExtraccionMetadatos,
                PARAMETROS);

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.ingerirPdf(tempDir.resolve("missing.pdf"), "   "));
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.ingerirPdf(tempDir.resolve("missing.pdf"), null));
    }

    @Test
    void fragmentacionAceptaTextoNuloOVacio() {
        assertTrue(ServicioIngesta.fragmentar(null, 10, 0).isEmpty());
        assertTrue(ServicioIngesta.fragmentar("", 10, 0).isEmpty());
    }

    @Test
    void unPdfSinTextoNoGeneraVectoresNiMetadatos() throws Exception {
        Path pdf = crearPdfVacio();
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                clienteQdrant,
                servicioExtraccionMetadatos,
                PARAMETROS);

        servicio.ingerirPdf(pdf, "vacio", null);
        servicio.ingerirPdf(pdf, "vacio", "/");

        verify(clienteQdrant, times(2)).eliminarPorIdDocumento("vacio");
        verify(generadorVectores, never()).generarVectores(anyList());
        verify(servicioExtraccionMetadatos, never())
                .extraerYGuardarMetadatosLuchador(eq("vacio"), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void procesaElLoteDentroDelRecorridoCuandoAlcanzaElMaximo() throws Exception {
        Path pdf = crearPdf("abcdefghijklmnopqrstuvwxyz ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                clienteQdrant,
                servicioExtraccionMetadatos,
                new ParametrosIngesta(1, 20, 0));
        when(generadorVectores.generarVectores(anyList()))
                .thenAnswer(invocation -> List.of(new float[] { 0.1f, 0.2f }));

        servicio.ingerirPdf(pdf, "lotes", "   ");

        verify(generadorVectores, times(3)).generarVectores(anyList());
        verify(clienteQdrant, times(3)).insertarOActualizar(anyList(), anyList());
    }

    @Test
    void contemplaUnaRutaSinNombreDeArchivo() {
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                clienteQdrant,
                servicioExtraccionMetadatos,
                PARAMETROS);

        assertThrows(Exception.class, () -> servicio.ingerirPdf(Path.of("\\"), "raiz"));
    }

    private Path crearPdf(String texto) throws Exception {
        Path ruta = tempDir.resolve("fighter.pdf");
        try (PDDocument documento = new PDDocument()) {
            PDPage pagina = new PDPage();
            documento.addPage(pagina);
            try (PDPageContentStream flujo = new PDPageContentStream(documento, pagina)) {
                flujo.beginText();
                flujo.setFont(PDType1Font.HELVETICA, 12);
                flujo.newLineAtOffset(50, 700);
                flujo.showText(texto);
                flujo.endText();
            }
            documento.save(ruta.toFile());
        }
        return ruta;
    }

    private Path crearPdfVacio() throws Exception {
        Path ruta = tempDir.resolve("vacio.pdf");
        try (PDDocument documento = new PDDocument()) {
            documento.addPage(new PDPage());
            documento.save(ruta.toFile());
        }
        return ruta;
    }
}
