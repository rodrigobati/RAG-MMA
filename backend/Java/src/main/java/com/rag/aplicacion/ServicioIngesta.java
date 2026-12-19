package com.rag.aplicacion;

import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.modelo.FichaCve;
import com.rag.aplicacion.puerto.CatalogoCve;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ServicioIngesta {
    private final GeneradorVectores generadorVectores;
    private final AlmacenDocumental almacenDocumental;
    private final ParametrosIngesta parametros;
    private CatalogoCve catalogoCve;
    private ParametrosIngesta parametrosPdf;

    public ServicioIngesta(
            GeneradorVectores generadorVectores,
            AlmacenDocumental almacenDocumental,
            ParametrosIngesta parametros,
            CatalogoCve catalogoCve) {
        this(generadorVectores, almacenDocumental, parametros, catalogoCve, parametros.tamanioFragmento());
    }

    @Autowired
    public ServicioIngesta(
            GeneradorVectores generadorVectores,
            AlmacenDocumental almacenDocumental,
            ParametrosIngesta parametros,
            CatalogoCve catalogoCve,
            @Value("${rag.ingesta.tamanio-fragmento-pdf:3000}") int tamanioFragmentoPdf) {
        this.generadorVectores = generadorVectores;
        this.almacenDocumental = almacenDocumental;
        this.parametros = parametros;
        this.catalogoCve = catalogoCve;
        this.parametrosPdf = new ParametrosIngesta(
                parametros.tamanioLote(), tamanioFragmentoPdf, parametros.solapamiento());
    }

    /** Incorpora contenido ya obtenido y devuelve su identidad estable en el almacén. */
    public String ingerirDocumento(DocumentoFuente documento) throws Exception {
        Objects.requireNonNull(documento, "El documento es obligatorio");
        String referencia = documento.referencia();
        String identidad = referencia.length() + ":" + referencia + documento.identificador();
        String idDocumento = "fuente-" + UUID.nameUUIDFromBytes(
                identidad.getBytes(StandardCharsets.UTF_8));
        catalogoCve.eliminarPorDocumento(idDocumento);
        almacenDocumental.eliminarPorIdDocumento(idDocumento);
        List<FragmentoDocumental> lote = new ArrayList<>();
        agregarFragmentos(documento.contenido(), idDocumento, referencia, null, lote);
        procesarLote(lote);
        documento.datosCve().ifPresent(datos -> catalogoCve.guardar(new FichaCve(idDocumento, referencia, datos)));
        return idDocumento;
    }

    public void ingerirPdf(
            Path ruta,
            String idDocumento) throws Exception {
        ingerirPdf(
                ruta,
                idDocumento,
                ruta.getFileName() != null
                        ? ruta.getFileName().toString()
                        : null);
    }

    public void ingerirPdf(
            Path ruta,
            String idDocumento,
            String nombreFuente) throws Exception {
        if (idDocumento == null || idDocumento.isBlank()) {
            throw new IllegalArgumentException(
                    "idDocumento no puede estar vacío");
        }

        String fuenteCita =
                normalizarNombreFuente(nombreFuente, idDocumento);
        System.out.println("Iniciando ingesta de PDF: " + ruta);

        try (PDDocument documento = PDDocument.load(ruta.toFile())) {
            PDFTextStripper extractorTexto = new PDFTextStripper();
            List<FragmentoDocumental> lote = new ArrayList<>();

            int totalPaginas = documento.getNumberOfPages();
            System.out.println("Total de páginas: " + totalPaginas);

            catalogoCve.eliminarPorDocumento(idDocumento);
            almacenDocumental.eliminarPorIdDocumento(idDocumento);

            for (int pagina = 1; pagina <= totalPaginas; pagina++) {
                System.out.println(
                        "Procesando página "
                                + pagina
                                + "/"
                                + totalPaginas);
                extractorTexto.setStartPage(pagina);
                extractorTexto.setEndPage(pagina);

                String texto = extractorTexto.getText(documento);
                System.out.println("=== PÁGINA " + pagina + " ===");
                System.out.println(
                        "Longitud del texto extraído: "
                                + (texto != null ? texto.length() : 0)
                                + " caracteres");

                int cantidadFragmentos = agregarFragmentos(
                        texto, idDocumento, fuenteCita, pagina, lote);

                System.out.println(
                        "Total de fragmentos generados de la página "
                                + pagina
                                + ": "
                                + cantidadFragmentos);
            }

            procesarLote(lote);
        }
    }

    private int agregarFragmentos(String texto, String idDocumento, String nombreFuente,
            Integer pagina, List<FragmentoDocumental> lote) throws Exception {
        if (texto == null || texto.isBlank()) {
            return 0;
        }
        int indiceFragmento = 0;
        int inicio = 0;
        ParametrosIngesta fragmentacion = pagina == null ? parametros : parametrosPdf;
        while (inicio < texto.length()) {
            int fin = Math.min(inicio + fragmentacion.tamanioFragmento(), texto.length());
            String pasaje = texto.substring(inicio, fin).trim();
            if (!pasaje.isEmpty()) {
                indiceFragmento++;
                lote.add(new FragmentoDocumental(idDocumento, nombreFuente, pagina,
                        indiceFragmento, inicio, fin, pasaje));
                if (lote.size() >= parametros.tamanioLote()) {
                    procesarLote(lote);
                }
            }
            if (fin == texto.length()) {
                break;
            }
            inicio = fin - fragmentacion.solapamiento();
        }
        return indiceFragmento;
    }

    private void procesarLote(List<FragmentoDocumental> fragmentos) throws Exception {
        if (fragmentos.isEmpty()) {
            return;
        }
        List<String> textos = fragmentos.stream().map(FragmentoDocumental::texto).toList();
        System.out.println(
                "Procesando lote de "
                        + textos.size()
                        + " fragmentos...");
        List<float[]> vectores =
                generadorVectores.generarVectores(textos);
        if (vectores.size() != fragmentos.size()) {
            throw new IllegalStateException(
                    "La cantidad de vectores no coincide con "
                            + "la cantidad de fragmentos");
        }

        List<FragmentoVectorizado> fragmentosVectorizados =
                new ArrayList<>(fragmentos.size());
        for (int indice = 0; indice < fragmentos.size(); indice++) {
            fragmentosVectorizados.add(new FragmentoVectorizado(
                    fragmentos.get(indice),
                    vectores.get(indice)));
        }
        almacenDocumental.guardar(fragmentosVectorizados);
        fragmentos.clear();
    }

    private String normalizarNombreFuente(
            String nombreFuente,
            String idDocumento) {
        if (nombreFuente == null || nombreFuente.isBlank()) {
            return idDocumento + ".pdf";
        }

        String normalizado =
                nombreFuente.replace('\\', '/').trim();
        int ultimoSeparador = normalizado.lastIndexOf('/');
        if (ultimoSeparador >= 0) {
            normalizado = normalizado.substring(ultimoSeparador + 1);
        }

        return normalizado.isBlank()
                ? idDocumento + ".pdf"
                : normalizado;
    }
}
