package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.rag.error.ExcepcionServicioExterno;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ClienteQdrant {
    private final String urlBase;
    private final String coleccion;
    private final int dimensiones;
    private final String distancia;
    private final double umbralPuntuacion;
    private final ClienteHttp clienteHttp;

    public ClienteQdrant(
            String urlBase,
            String coleccion,
            int dimensiones,
            String distancia,
            double umbralPuntuacion,
            ClienteHttp clienteHttp) {
        this.urlBase = urlBase;
        this.coleccion = coleccion;
        this.dimensiones = dimensiones;
        this.distancia = distancia;
        this.umbralPuntuacion = umbralPuntuacion;
        this.clienteHttp = clienteHttp;
    }

    public void asegurarColeccion() throws Exception {
        System.out.println("\n=== INICIALIZANDO COLECCIÓN ===");
        System.out.println("Nombre: " + coleccion);
        System.out.println("URL base: " + urlBase);

        Map<String, Object> cuerpo = Map.of(
                "vectors",
                Map.of(
                        "size", dimensiones,
                        "distance", distancia));
        try {
            clienteHttp.enviarPutJson(
                    urlBase + "/collections/" + coleccion,
                    cuerpo,
                    JsonNode.class);
            System.out.println(
                    "Colección '" + coleccion + "' creada");
        } catch (ExcepcionServicioExterno excepcion) {
            System.out.println(
                    "Error al crear la colección: "
                            + excepcion.getMessage());
            if (excepcion.estadoServicioExterno() == null
                    || excepcion.estadoServicioExterno() != 409) {
                throw excepcion;
            }
            System.out.println(
                    "La colección ya existía; se conserva sin cambios");
        }
        System.out.println("=== FIN DE INICIALIZACIÓN ===\n");
    }

    public void insertarOActualizar(
            List<float[]> vectores,
            List<Map<String, Object>> cargasUtiles) throws Exception {
        System.out.println(
                "\n--- INSERCIÓN O ACTUALIZACIÓN EN QDRANT ---");
        System.out.println("Vectores recibidos: " + vectores.size());
        System.out.println(
                "Cargas útiles recibidas: " + cargasUtiles.size());

        List<String> ids = new ArrayList<>();
        List<List<Float>> listasVectores = new ArrayList<>();

        for (int indice = 0; indice < vectores.size(); indice++) {
            Map<String, Object> cargaUtil = cargasUtiles.get(indice);
            String id = generarIdPuntoDeterminista(cargaUtil);
            ids.add(id);

            float[] vector = vectores.get(indice);
            List<Float> listaVector =
                    new ArrayList<>(vector.length);
            for (float valor : vector) {
                listaVector.add(valor);
            }
            listasVectores.add(listaVector);

            if (indice == 0) {
                System.out.println(
                        "Primer vector: "
                                + vector.length
                                + " dimensiones");
                System.out.println(
                        "Primera carga útil - ID documento: "
                                + cargaUtil.get("doc_id")
                                + ", página: "
                                + cargaUtil.get("page"));
            }
        }

        System.out.println(
                "Enviando " + ids.size() + " puntos a Qdrant");

        Map<String, Object> lote = new LinkedHashMap<>();
        lote.put("ids", ids);
        lote.put("vectors", listasVectores);
        lote.put("payloads", cargasUtiles);

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("batch", lote);

        clienteHttp.enviarPutJson(
                urlBase
                        + "/collections/"
                        + coleccion
                        + "/points?wait=true",
                cuerpo,
                JsonNode.class);
        System.out.println("Inserción o actualización exitosa");
        System.out.println("--- FIN DE ENVÍO A QDRANT ---\n");
    }

    public void eliminarPorIdDocumento(String idDocumento)
            throws Exception {
        if (idDocumento == null || idDocumento.isBlank()) {
            throw new IllegalArgumentException(
                    "idDocumento no puede estar vacío");
        }

        Map<String, Object> coincidencia =
                Map.of("value", idDocumento);
        Map<String, Object> condicion = Map.of(
                "key", "doc_id",
                "match", coincidencia);
        Map<String, Object> filtro =
                Map.of("must", List.of(condicion));
        Map<String, Object> cuerpo =
                Map.of("filter", filtro);

        System.out.println(
                "Eliminando fragmentos anteriores del documento: "
                        + idDocumento);
        clienteHttp.enviarPostJson(
                urlBase
                        + "/collections/"
                        + coleccion
                        + "/points/delete?wait=true",
                cuerpo,
                JsonNode.class);
        System.out.println("Fragmentos anteriores eliminados");
    }

    private String generarIdPuntoDeterminista(
            Map<String, Object> cargaUtil) {
        Object idDocumento = cargaUtil.get("doc_id");
        Object pagina = cargaUtil.get("page");
        Object indiceFragmento = cargaUtil.get("chunk_index");

        if (idDocumento == null
                || pagina == null
                || indiceFragmento == null) {
            throw new IllegalArgumentException(
                    "La carga útil debe contener doc_id, page "
                            + "y chunk_index para generar un ID estable");
        }

        String clavePunto =
                idDocumento + ":" + pagina + ":" + indiceFragmento;
        return UUID.nameUUIDFromBytes(
                        clavePunto.getBytes(StandardCharsets.UTF_8))
                .toString();
    }

    public JsonNode buscar(float[] vectorConsulta, int k)
            throws Exception {
        return buscar(vectorConsulta, k, List.of());
    }

    public JsonNode buscar(
            float[] vectorConsulta,
            int k,
            List<String> idsDocumentosPermitidos) throws Exception {
        System.out.println("\n--- BÚSQUEDA EN QDRANT ---");
        System.out.println(
                "K: " + k
                        + ", umbral de puntuación: "
                        + umbralPuntuacion);
        System.out.println(
                "Vector de consulta: "
                        + vectorConsulta.length
                        + " dimensiones");

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("vector", vectorConsulta);
        cuerpo.put("limit", k);
        cuerpo.put("with_payload", true);
        cuerpo.put("score_threshold", umbralPuntuacion);

        if (idsDocumentosPermitidos != null
                && !idsDocumentosPermitidos.isEmpty()) {
            Map<String, Object> coincidencia =
                    Map.of("any", idsDocumentosPermitidos);
            Map<String, Object> condicion = Map.of(
                    "key", "doc_id",
                    "match", coincidencia);
            cuerpo.put(
                    "filter",
                    Map.of("must", List.of(condicion)));
            System.out.println(
                    "Filtro de documentos aplicado: "
                            + idsDocumentosPermitidos);
        } else {
            System.out.println("Búsqueda sin filtro de documentos");
        }

        try {
            JsonNode resultado = clienteHttp.enviarPostJson(
                    urlBase
                            + "/collections/"
                            + coleccion
                            + "/points/search",
                    cuerpo,
                    JsonNode.class);
            int cantidad = resultado.get("result").size();
            System.out.println(
                    "Resultados encontrados: " + cantidad);
            System.out.println("--- FIN DE BÚSQUEDA ---\n");
            return resultado;
        } catch (Exception excepcion) {
            System.err.println(
                    "Falló la búsqueda en Qdrant: "
                            + excepcion.getMessage());
            System.out.println(
                    "--- FIN DE BÚSQUEDA CON ERROR ---\n");
            throw excepcion;
        }
    }
}
