package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.error.ExcepcionServicioExterno;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ClienteQdrant implements AlmacenDocumental {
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

    @Override
    public void inicializar() throws Exception {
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
                    "La colección ya existía; se verifica su configuración");
            validarConfiguracionColeccionExistente();
        }
        System.out.println("=== FIN DE INICIALIZACIÓN ===\n");
    }

    private void validarConfiguracionColeccionExistente()
            throws Exception {
        JsonNode respuesta = clienteHttp.obtenerJson(
                urlBase + "/collections/" + coleccion,
                JsonNode.class);
        JsonNode configuracionVectores = respuesta
                .path("result")
                .path("config")
                .path("params")
                .path("vectors");
        JsonNode tamanio = configuracionVectores.path("size");
        if (!tamanio.canConvertToInt()) {
            throw configuracionColeccionIncompatible(
                    "no se pudo determinar su cantidad de dimensiones");
        }

        int dimensionesExistentes = tamanio.asInt();
        if (dimensionesExistentes != dimensiones) {
            throw configuracionColeccionIncompatible(
                    "tiene " + dimensionesExistentes
                            + " dimensiones y se esperaban "
                            + dimensiones);
        }

        String distanciaExistente = configuracionVectores
                .path("distance")
                .asText();
        if (!distancia.equalsIgnoreCase(distanciaExistente)) {
            throw configuracionColeccionIncompatible(
                    "usa distancia " + distanciaExistente
                            + " y se esperaba " + distancia);
        }

        System.out.println(
                "La colección existente es compatible: "
                        + dimensionesExistentes
                        + " dimensiones, distancia "
                        + distanciaExistente);
    }

    private ExcepcionServicioExterno configuracionColeccionIncompatible(
            String detalle) {
        return new ExcepcionServicioExterno(
                "Qdrant",
                "La colección '" + coleccion
                        + "' no es compatible: " + detalle
                        + ". Configure otra colección o migre los datos existentes");
    }

    @Override
    public void guardar(List<FragmentoVectorizado> fragmentos)
            throws Exception {
        System.out.println(
                "\n--- INSERCIÓN O ACTUALIZACIÓN EN QDRANT ---");
        System.out.println("Fragmentos recibidos: " + fragmentos.size());

        List<String> ids = new ArrayList<>();
        List<List<Float>> listasVectores = new ArrayList<>();
        List<Map<String, Object>> cargasUtiles = new ArrayList<>();

        for (int indice = 0; indice < fragmentos.size(); indice++) {
            FragmentoVectorizado fragmentoVectorizado =
                    fragmentos.get(indice);
            FragmentoDocumental fragmento =
                    fragmentoVectorizado.fragmento();
            Map<String, Object> cargaUtil = cargaUtil(fragmento);
            String id = generarIdPuntoDeterminista(fragmento);
            ids.add(id);
            cargasUtiles.add(cargaUtil);

            float[] vector = fragmentoVectorizado.vector();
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

    @Override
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
            FragmentoDocumental fragmento) {
        if (fragmento.idDocumento() == null
                || fragmento.idDocumento().isBlank()) {
            throw new IllegalArgumentException(
                    "El fragmento debe contener un idDocumento "
                            + "para generar un ID estable");
        }

        String clavePunto =
                fragmento.idDocumento()
                        + ":"
                        + fragmento.pagina()
                        + ":"
                        + fragmento.indiceFragmento();
        return UUID.nameUUIDFromBytes(
                        clavePunto.getBytes(StandardCharsets.UTF_8))
                .toString();
    }

    @Override
    public List<FragmentoRecuperado> buscar(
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
            List<FragmentoRecuperado> fragmentos =
                    convertirResultados(resultado);
            System.out.println(
                    "Resultados encontrados: " + fragmentos.size());
            System.out.println("--- FIN DE BÚSQUEDA ---\n");
            return fragmentos;
        } catch (Exception excepcion) {
            System.err.println(
                    "Falló la búsqueda en Qdrant: "
                            + excepcion.getMessage());
            System.out.println(
                    "--- FIN DE BÚSQUEDA CON ERROR ---\n");
            throw excepcion;
        }
    }

    private Map<String, Object> cargaUtil(
            FragmentoDocumental fragmento) {
        Map<String, Object> cargaUtil = new LinkedHashMap<>();
        cargaUtil.put("doc_id", fragmento.idDocumento());
        cargaUtil.put("source_name", fragmento.nombreFuente());
        cargaUtil.put("page", fragmento.pagina());
        cargaUtil.put("chunk_index", fragmento.indiceFragmento());
        cargaUtil.put("char_start", fragmento.caracterInicio());
        cargaUtil.put("char_end", fragmento.caracterFin());
        cargaUtil.put("text", fragmento.texto());
        return cargaUtil;
    }

    private List<FragmentoRecuperado> convertirResultados(
            JsonNode respuesta) {
        JsonNode resultados = respuesta.path("result");
        if (!resultados.isArray()) {
            throw new ExcepcionServicioExterno(
                    "Qdrant",
                    "Qdrant devolvió una respuesta de búsqueda inválida");
        }

        List<FragmentoRecuperado> fragmentos = new ArrayList<>();
        for (JsonNode punto : resultados) {
            JsonNode cargaUtil = punto.path("payload");
            String idDocumento =
                    cargaUtil.path("doc_id").asText("");
            String nombreFuente =
                    cargaUtil.path("source_name").asText("");
            if (nombreFuente.isBlank()) {
                nombreFuente = idDocumento;
            }
            fragmentos.add(new FragmentoRecuperado(
                    punto.path("id").asText(""),
                    idDocumento,
                    nombreFuente,
                    cargaUtil.path("page").asInt(0),
                    cargaUtil.path("chunk_index").asInt(0),
                    enteroONulo(cargaUtil, "char_start"),
                    enteroONulo(cargaUtil, "char_end"),
                    punto.path("score").asDouble(0.0),
                    cargaUtil.path("text").asText("")));
        }
        return List.copyOf(fragmentos);
    }

    private Integer enteroONulo(JsonNode nodo, String campo) {
        JsonNode valor = nodo.get(campo);
        return valor == null
                        || valor.isNull()
                        || !valor.canConvertToInt()
                ? null
                : valor.asInt();
    }
}
