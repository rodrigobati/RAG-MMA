package com.rag.aplicacion;

import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class ServicioIngesta {
    private final GeneradorVectores generadorVectores;
    private final AlmacenDocumental almacenDocumental;
    private final ServicioExtraccionMetadatos extractorMetadatos;
    private final ParametrosIngesta parametros;

    public ServicioIngesta(
            GeneradorVectores generadorVectores,
            AlmacenDocumental almacenDocumental,
            ServicioExtraccionMetadatos extractorMetadatos,
            ParametrosIngesta parametros) {
        this.generadorVectores = generadorVectores;
        this.almacenDocumental = almacenDocumental;
        this.extractorMetadatos = extractorMetadatos;
        this.parametros = parametros;
    }

    static List<String> fragmentar(
            String texto,
            int tamanioMaximo,
            int solapamiento) {
        if (texto == null || texto.isEmpty()) {
            return new ArrayList<>();
        }
        if (tamanioMaximo <= 0) {
            throw new IllegalArgumentException(
                    "tamanioMaximo debe ser mayor a cero");
        }
        if (solapamiento < 0 || solapamiento >= tamanioMaximo) {
            throw new IllegalArgumentException(
                    "solapamiento debe estar entre cero y tamanioMaximo - 1");
        }

        List<String> fragmentos = new ArrayList<>();
        int inicio = 0;
        int longitud = texto.length();
        while (inicio < longitud) {
            int fin = Math.min(inicio + tamanioMaximo, longitud);
            if (fin > inicio) {
                fragmentos.add(texto.substring(inicio, fin));
            }
            if (fin >= longitud) {
                break;
            }
            int siguiente = fin - solapamiento;
            inicio = siguiente > inicio ? siguiente : fin;
        }
        return fragmentos;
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

        StringBuilder textoDocumentoCompleto = new StringBuilder();
        try (PDDocument documento = PDDocument.load(ruta.toFile())) {
            PDFTextStripper extractorTexto = new PDFTextStripper();
            List<String> textosLote = new ArrayList<>();
            List<FragmentoDocumental> fragmentosLote =
                    new ArrayList<>();

            int totalPaginas = documento.getNumberOfPages();
            System.out.println("Total de páginas: " + totalPaginas);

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

                if (texto != null && !texto.isEmpty()) {
                    textoDocumentoCompleto
                            .append(texto)
                            .append("\n\n");
                }
                if (texto == null || texto.trim().isEmpty()) {
                    System.out.println("Página vacía, omitida");
                    continue;
                }

                int cantidadFragmentos = 0;
                int longitud = texto.length();
                int inicio = 0;

                while (inicio < longitud) {
                    int fin = Math.min(
                            inicio + parametros.tamanioFragmento(),
                            longitud);
                    if (fin > inicio) {
                        String fragmento =
                                texto.substring(inicio, fin).trim();
                        if (!fragmento.isEmpty()) {
                            cantidadFragmentos++;
                            textosLote.add(fragmento);
                            fragmentosLote.add(new FragmentoDocumental(
                                    idDocumento,
                                    fuenteCita,
                                    pagina,
                                    cantidadFragmentos,
                                    inicio,
                                    fin,
                                    fragmento));

                            if (textosLote.size()
                                    >= parametros.tamanioLote()) {
                                procesarLote(
                                        textosLote,
                                        fragmentosLote);
                            }
                        }
                    }

                    if (fin >= longitud) {
                        break;
                    }
                    inicio = fin - parametros.solapamiento();
                    if (inicio
                            <= fin - parametros.tamanioFragmento()
                            || inicio >= longitud) {
                        inicio = fin;
                    }
                }

                System.out.println(
                        "Total de fragmentos generados de la página "
                                + pagina
                                + ": "
                                + cantidadFragmentos);
            }

            if (!textosLote.isEmpty()) {
                procesarLote(textosLote, fragmentosLote);
            }

            System.out.println(
                    "\n=== EXTRAYENDO METADATOS ESTRUCTURADOS ===");
            if (textoDocumentoCompleto.length() > 0) {
                extractorMetadatos.extraerYGuardarMetadatosLuchador(
                        idDocumento,
                        textoDocumentoCompleto.toString());
            } else {
                System.out.println(
                        "No se pudo extraer texto del documento "
                                + "para generar metadatos");
            }
        }
    }

    private void procesarLote(
            List<String> textos,
            List<FragmentoDocumental> fragmentos) throws Exception {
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
        textos.clear();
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
