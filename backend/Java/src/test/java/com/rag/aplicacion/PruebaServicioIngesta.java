package com.rag.aplicacion;

import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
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
    private AlmacenDocumental almacenDocumental;

    @TempDir
    Path tempDir;

    @Test
    void fragmentacionConservaSolapamientoYTerminaAlFinalDelDocumento() throws Exception {
        ServicioIngesta servicio = new ServicioIngesta(generadorVectores, almacenDocumental,
                new ParametrosIngesta(2, 4, 1), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        List<FragmentoDocumental> guardados = capturarFragmentos();

        String id = servicio.ingerirDocumento(new DocumentoFuente(
                "aviso", "abcdefghij", "https://example.invalid/aviso"));

        assertEquals(List.of("abcd", "defg", "ghij"),
                guardados.stream().map(FragmentoDocumental::texto).toList());
        assertEquals(List.of(0, 3, 6),
                guardados.stream().map(FragmentoDocumental::caracterInicio).toList());
        assertEquals(List.of(4, 7, 10),
                guardados.stream().map(FragmentoDocumental::caracterFin).toList());
        assertEquals(List.of(1, 2, 3),
                guardados.stream().map(FragmentoDocumental::indiceFragmento).toList());
        for (FragmentoDocumental fragmento : guardados) {
            assertNull(fragmento.pagina());
            assertEquals("https://example.invalid/aviso", fragmento.nombreFuente());
            assertEquals(id, fragmento.idDocumento());
        }
        verify(almacenDocumental).eliminarPorIdDocumento(id);
        verify(almacenDocumental, times(2)).guardar(anyList());
    }

    @Test
    void fragmentacionRechazaConfiguracionInvalida() {
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(8, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(8, 4, 4));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosIngesta(8, 4, -1));
    }

    @Test
    void ingestaRepetidaReemplazaDocumentoYConservaUbicaciones() throws Exception {
        Path pdf = crearPdf("El aviso describe las versiones afectadas del servidor.");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                PARAMETROS, org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        when(generadorVectores.generarVectores(anyList())).thenAnswer(invocation -> {
            List<String> textos = invocation.getArgument(0);
            return textos.stream().map(texto -> new float[] { 0.1f, 0.2f, 0.3f }).toList();
        });
        List<List<FragmentoVectorizado>> instantaneasFragmentos =
                new ArrayList<>();
        doAnswer(invocation -> {
            List<FragmentoVectorizado> fragmentos =
                    invocation.getArgument(0);
            instantaneasFragmentos.add(List.copyOf(fragmentos));
            return null;
        }).when(almacenDocumental).guardar(anyList());

        servicio.ingerirPdf(pdf, "aviso-servidor", "C:\\documentos\\aviso.pdf");
        servicio.ingerirPdf(pdf, "aviso-servidor", "C:\\documentos\\aviso.pdf");

        verify(almacenDocumental, times(2))
                .eliminarPorIdDocumento("aviso-servidor");
        assertEquals(2, instantaneasFragmentos.size());
        FragmentoVectorizado primero =
                instantaneasFragmentos.get(0).get(0);
        FragmentoVectorizado repetido =
                instantaneasFragmentos.get(1).get(0);
        assertEquals(
                primero.fragmento(),
                repetido.fragmento());
        assertEquals("aviso.pdf", primero.fragmento().nombreFuente());
        assertEquals(1, primero.fragmento().pagina());
        assertEquals(1, primero.fragmento().indiceFragmento());
    }

    @Test
    void ingestaRechazaIdDocumentoVacioAntesDeLeerArchivo() {
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                PARAMETROS, org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.ingerirPdf(tempDir.resolve("missing.pdf"), "   "));
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.ingerirPdf(tempDir.resolve("missing.pdf"), null));
    }

    @Test
    void rechazaUnDocumentoNuloAntesDeModificarElAlmacen() {
        ServicioIngesta servicio = new ServicioIngesta(generadorVectores, almacenDocumental, PARAMETROS, org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));

        assertThrows(NullPointerException.class, () -> servicio.ingerirDocumento(null));
        org.mockito.Mockito.verifyNoInteractions(almacenDocumental, generadorVectores);
    }

    @Test
    void pdfYDocumentoFuenteUtilizanLaMismaFragmentacionConSusLocalizadores() throws Exception {
        Path pdf = crearPdf("abcdefghijklmnopqrstuvwxyz");
        String texto;
        try (PDDocument documento = PDDocument.load(pdf.toFile())) {
            texto = new PDFTextStripper().getText(documento);
        }
        ServicioIngesta servicio = new ServicioIngesta(generadorVectores, almacenDocumental,
                new ParametrosIngesta(2, 9, 3), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        List<FragmentoDocumental> guardados = capturarFragmentos();

        servicio.ingerirPdf(pdf, "pdf", "aviso.pdf");
        List<FragmentoDocumental> desdePdf = List.copyOf(guardados);
        guardados.clear();
        servicio.ingerirDocumento(new DocumentoFuente("aviso", texto, "https://example.invalid/aviso"));

        assertEquals(desdePdf.stream().map(FragmentoDocumental::texto).toList(),
                guardados.stream().map(FragmentoDocumental::texto).toList());
        assertEquals(desdePdf.stream().map(FragmentoDocumental::caracterInicio).toList(),
                guardados.stream().map(FragmentoDocumental::caracterInicio).toList());
        assertEquals(desdePdf.stream().map(FragmentoDocumental::caracterFin).toList(),
                guardados.stream().map(FragmentoDocumental::caracterFin).toList());
        assertTrue(desdePdf.stream().allMatch(fragmento -> fragmento.pagina() == 1));
        assertTrue(guardados.stream().allMatch(fragmento -> fragmento.pagina() == null));
    }

    @Test
    void omiteVentanasVaciasYConservaPosicionesDelTextoAnteriorAlRecorte() throws Exception {
        ServicioIngesta servicio = new ServicioIngesta(generadorVectores, almacenDocumental,
                new ParametrosIngesta(2, 4, 1), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        List<FragmentoDocumental> guardados = capturarFragmentos();

        servicio.ingerirDocumento(new DocumentoFuente("aviso", "      abcdef", "fuente:aviso"));

        assertEquals(List.of("a", "abcd", "def"),
                guardados.stream().map(FragmentoDocumental::texto).toList());
        assertEquals(3, guardados.get(0).caracterInicio());
        assertEquals(7, guardados.get(0).caracterFin());
        assertEquals(1, guardados.get(0).indiceFragmento());
    }

    private List<FragmentoDocumental> capturarFragmentos() throws Exception {
        List<FragmentoDocumental> guardados = new ArrayList<>();
        when(generadorVectores.generarVectores(anyList())).thenAnswer(invocacion -> {
            List<String> textos = invocacion.getArgument(0);
            return textos.stream().map(texto -> new float[]{0.1f, 0.2f}).toList();
        });
        doAnswer(invocacion -> {
            List<FragmentoVectorizado> lote = invocacion.getArgument(0);
            lote.stream().map(FragmentoVectorizado::fragmento).forEach(guardados::add);
            return null;
        }).when(almacenDocumental).guardar(anyList());
        return guardados;
    }

    @Test
    void usaFragmentosPdfMasGrandesSinCambiarLosDocumentosFuente() throws Exception {
        Path pdf = crearPdf("contenido documental ".repeat(60));
        String texto;
        try (PDDocument documento = PDDocument.load(pdf.toFile())) {
            texto = new PDFTextStripper().getText(documento);
        }
        var servicio = new ServicioIngesta(generadorVectores, almacenDocumental,
                new ParametrosIngesta(8, 600, 50),
                org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class), 3000);
        var guardados = capturarFragmentos();
        servicio.ingerirPdf(pdf, "aviso-pdf");
        assertEquals(1, guardados.size());
        assertTrue(guardados.get(0).texto().length() > 600);
        assertEquals(texto.trim(), guardados.get(0).texto());

        guardados.clear();
        servicio.ingerirDocumento(new DocumentoFuente("aviso", texto, "https://example.invalid/aviso"));
        assertTrue(guardados.size() > 1);
        assertEquals(600, guardados.get(0).caracterFin());
        assertEquals(550, guardados.get(1).caracterInicio());
        assertTrue(guardados.stream().allMatch(fragmento -> fragmento.pagina() == null));
    }

    @Test
    void validaElSolapamientoTambienParaLaFragmentacionPdf() {
        assertThrows(IllegalArgumentException.class, () -> new ServicioIngesta(
                generadorVectores, almacenDocumental, new ParametrosIngesta(8, 600, 50),
                org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class), 50));
    }

    @Test
    void unPdfSinTextoNoGeneraVectores() throws Exception {
        Path pdf = crearPdfVacio();
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                PARAMETROS, org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));

        servicio.ingerirPdf(pdf, "vacio", null);
        servicio.ingerirPdf(pdf, "vacio", "/");

        verify(almacenDocumental, times(2))
                .eliminarPorIdDocumento("vacio");
        verify(generadorVectores, never()).generarVectores(anyList());
    }

    @Test
    void procesaElLoteDentroDelRecorridoCuandoAlcanzaElMaximo() throws Exception {
        Path pdf = crearPdf("abcdefghijklmnopqrstuvwxyz ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                new ParametrosIngesta(1, 20, 0), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        when(generadorVectores.generarVectores(anyList()))
                .thenAnswer(invocation -> List.of(new float[] { 0.1f, 0.2f }));

        servicio.ingerirPdf(pdf, "lotes", "   ");

        verify(generadorVectores, times(3)).generarVectores(anyList());
        verify(almacenDocumental, times(3)).guardar(anyList());
    }

    @Test
    void rechazaUnaCantidadDeVectoresDistintaALosFragmentos()
            throws Exception {
        Path pdf = crearPdf("contenido documental");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                PARAMETROS, org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        when(generadorVectores.generarVectores(anyList()))
                .thenReturn(List.of());

        IllegalStateException excepcion = assertThrows(
                IllegalStateException.class,
                () -> servicio.ingerirPdf(pdf, "documento"));

        assertTrue(excepcion.getMessage().contains(
                "cantidad de vectores no coincide"));
        verify(almacenDocumental, never()).guardar(anyList());
    }

    @Test
    void contemplaUnaRutaSinNombreDeArchivo() {
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                PARAMETROS, org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));

        assertThrows(Exception.class, () -> servicio.ingerirPdf(Path.of("\\"), "raiz"));
    }

    private Path crearPdf(String texto) throws Exception {
        Path ruta = tempDir.resolve("documento.pdf");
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
