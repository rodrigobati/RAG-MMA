package com.rag.aplicacion;

import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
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
    private AlmacenDocumental almacenDocumental;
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
    void ingestaRepetidaReemplazaDocumentoYConservaUbicaciones() throws Exception {
        Path pdf = crearPdf("Ilia Topuria tiene boxeo tecnico y grappling ofensivo.");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                servicioExtraccionMetadatos,
                PARAMETROS);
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

        servicio.ingerirPdf(pdf, "ilia-profile", "C:\\profiles\\ilia.pdf");
        servicio.ingerirPdf(pdf, "ilia-profile", "C:\\profiles\\ilia.pdf");

        verify(almacenDocumental, times(2))
                .eliminarPorIdDocumento("ilia-profile");
        verify(servicioExtraccionMetadatos, times(2))
                .extraerYGuardarMetadatosLuchador(eq("ilia-profile"), org.mockito.ArgumentMatchers.anyString());
        assertEquals(2, instantaneasFragmentos.size());
        FragmentoVectorizado primero =
                instantaneasFragmentos.get(0).get(0);
        FragmentoVectorizado repetido =
                instantaneasFragmentos.get(1).get(0);
        assertEquals(
                primero.fragmento(),
                repetido.fragmento());
        assertEquals("ilia.pdf", primero.fragmento().nombreFuente());
        assertEquals(1, primero.fragmento().pagina());
        assertEquals(1, primero.fragmento().indiceFragmento());
    }

    @Test
    void ingestaRechazaIdDocumentoVacioAntesDeLeerArchivo() {
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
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
                almacenDocumental,
                servicioExtraccionMetadatos,
                PARAMETROS);

        servicio.ingerirPdf(pdf, "vacio", null);
        servicio.ingerirPdf(pdf, "vacio", "/");

        verify(almacenDocumental, times(2))
                .eliminarPorIdDocumento("vacio");
        verify(generadorVectores, never()).generarVectores(anyList());
        verify(servicioExtraccionMetadatos, never())
                .extraerYGuardarMetadatosLuchador(eq("vacio"), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void procesaElLoteDentroDelRecorridoCuandoAlcanzaElMaximo() throws Exception {
        Path pdf = crearPdf("abcdefghijklmnopqrstuvwxyz ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        ServicioIngesta servicio = new ServicioIngesta(
                generadorVectores,
                almacenDocumental,
                servicioExtraccionMetadatos,
                new ParametrosIngesta(1, 20, 0));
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
                servicioExtraccionMetadatos,
                PARAMETROS);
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
