package com.rag.infraestructura;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.rag.aplicacion.modelo.FragmentoDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.FragmentoVectorizado;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.error.ExcepcionServicioExterno;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public class ClienteQdrant implements AlmacenDocumental {
    private static final String CAMPO_TEXTO = "text";
    private static final Pattern VERSION_ESTABLE = Pattern.compile(
            "(\\d{1,3})\\.(\\d{1,3})\\.\\d+(?:\\+[\\w.-]+)?");

    private final String urlBase;
    private final String coleccion;
    private final int dimensiones;
    private final String distancia;
    private final double umbralPuntuacion;
    private final boolean habilitarBm25;
    private final double saturacionBm25;
    private final double normalizacionBm25;
    private final int tiempoConsultaSegundos;
    private final ClienteHttp clienteHttp;
    private volatile boolean indiceLexicoPreparado;

    public ClienteQdrant(
            String urlBase,
            String coleccion,
            int dimensiones,
            String distancia,
            double umbralPuntuacion,
            boolean habilitarBm25,
            double saturacionBm25,
            double normalizacionBm25,
            int tiempoConsultaSegundos,
            ClienteHttp clienteHttp) {
        this.urlBase = urlBase.replaceFirst("/+$", "");
        this.coleccion = coleccion;
        this.dimensiones = dimensiones;
        this.distancia = distancia;
        this.umbralPuntuacion = umbralPuntuacion;
        this.habilitarBm25 = habilitarBm25;
        this.saturacionBm25 = saturacionBm25;
        this.normalizacionBm25 = normalizacionBm25;
        this.tiempoConsultaSegundos = tiempoConsultaSegundos;
        this.clienteHttp = clienteHttp;
    }

    @Override
    public synchronized void inicializar() throws Exception {
        try {
            if (habilitarBm25) {
                validarVersionBm25();
            }
            inicializarColeccion();
        } catch (Exception excepcion) {
            indiceLexicoPreparado = false;
            throw excepcion;
        }
    }

    private void validarVersionBm25() throws Exception {
        String version = clienteHttp.obtenerJson(urlBase + "/", JsonNode.class).path("version").asText();
        var partes = VERSION_ESTABLE.matcher(version);
        if (partes.matches()) {
            int mayor = Integer.parseInt(partes.group(1));
            int menor = Integer.parseInt(partes.group(2));
            if (mayor > 1 || (mayor == 1 && menor >= 20)) {
                return;
            }
        }
        throw new ExcepcionServicioExterno("Qdrant", "BM25 requiere Qdrant 1.20.0 o posterior");
    }

    private void inicializarColeccion() throws Exception {
        System.out.println("\n=== INICIALIZANDO COLECCIÓN ===");
        System.out.println("Nombre: " + coleccion);
        System.out.println("URL base: " + urlBase);

        Map<String, Object> cuerpo = Map.of(
                "vectors",
                Map.of(
                        "size", dimensiones,
                        "distance", distancia));
        JsonNode informacion = null;
        try {
            clienteHttp.enviarPutJson(
                    urlColeccion(),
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
            informacion = obtenerInformacionColeccion();
            validarConfiguracionColeccionExistente(informacion);
        }
        if (habilitarBm25) {
            prepararIndiceLexico(informacion == null ? obtenerInformacionColeccion() : informacion);
            indiceLexicoPreparado = true;
        }
        System.out.println("=== FIN DE INICIALIZACIÓN ===\n");
    }

    private String urlColeccion() {
        return urlBase + "/collections/" + coleccion;
    }

    private JsonNode obtenerInformacionColeccion() throws Exception {
        return clienteHttp.obtenerJson(urlColeccion(), JsonNode.class).path("result");
    }

    private void validarConfiguracionColeccionExistente(JsonNode informacion) {
        JsonNode configuracionVectores = informacion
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

    private void prepararIndiceLexico(JsonNode informacion) throws Exception {
        JsonNode esquema = informacion.path("payload_schema");
        if (!esquema.isObject()) {
            throw configuracionColeccionIncompatible("Qdrant no informó el esquema del payload");
        }

        JsonNode indice = esquema.path(CAMPO_TEXTO);
        ObjectNode parametros = parametrosIndiceLexico();
        if (!indice.isMissingNode()) {
            validarIndiceLexico(indice, parametros);
        }

        JsonNode faltantes = clienteHttp.enviarPostJson(
                urlColeccion() + "/points/count?timeout=" + tiempoConsultaSegundos,
                Map.of("exact", true, "filter",
                        Map.of("must", List.of(Map.of("is_empty", Map.of("key", CAMPO_TEXTO))))),
                JsonNode.class).path("result").path("count");
        if (!faltantes.isIntegralNumber() || faltantes.asLong() != 0) {
            throw configuracionColeccionIncompatible(
                    "no se pudo verificar que todos sus puntos tengan el campo text");
        }

        if (indice.isMissingNode()) {
            ObjectNode solicitud = parametros.deepCopy().put("scoring", true);
            JsonNode operacion = clienteHttp.enviarPutJson(
                    urlColeccion() + "/index?wait=true",
                    Map.of("field_name", CAMPO_TEXTO, "field_schema", solicitud),
                    JsonNode.class);
            if (!"completed".equals(operacion.path("result").path("status").asText())) {
                throw configuracionColeccionIncompatible("la creación del índice BM25 no se completó");
            }
            validarIndiceLexico(
                    obtenerInformacionColeccion().path("payload_schema").path(CAMPO_TEXTO), parametros);
        }
    }

    private static ObjectNode parametrosIndiceLexico() {
        ObjectNode parametros = JsonNodeFactory.instance.objectNode()
                .put("type", "text")
                .put("tokenizer", "word")
                .put("lowercase", true)
                .put("ascii_folding", true)
                .put("min_token_len", 1)
                .put("stopwords", "spanish");
        parametros.putObject("stemmer").put("type", "snowball").put("language", "spanish");
        parametros.putObject("scoring").put("type", "bm25");
        return parametros;
    }

    private void validarIndiceLexico(JsonNode indice, ObjectNode parametros) {
        if (!"text".equals(indice.path("data_type").asText())
                || !parametros.equals(indice.path("params"))) {
            throw configuracionColeccionIncompatible("su índice text no tiene la configuración BM25 esperada");
        }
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
                        + (fragmento.pagina() == null ? "sin-pagina" : fragmento.pagina())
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
        Map<String, Object> cuerpo = prepararConsulta(vectorConsulta, k, idsDocumentosPermitidos);
        cuerpo.put("score_threshold", umbralPuntuacion);
        return ejecutarConsulta(cuerpo, idsDocumentosPermitidos);
    }

    @Override
    public List<FragmentoRecuperado> buscarLexico(
            String pregunta,
            int k,
            List<String> idsDocumentosPermitidos) throws Exception {
        if (!indiceLexicoPreparado) {
            throw new ExcepcionServicioExterno(
                    "Qdrant", "El índice BM25 no está preparado. Ejecute POST /inicializar");
        }
        Map<String, Object> consulta = Map.of("text", Map.of(
                "query", pregunta,
                "scoring", Map.of("bm25", Map.of(
                        "k", saturacionBm25, "b", normalizacionBm25))));
        Map<String, Object> cuerpo = prepararConsulta(consulta, k, idsDocumentosPermitidos);
        cuerpo.put("using", CAMPO_TEXTO);
        return ejecutarConsulta(cuerpo, idsDocumentosPermitidos);
    }

    @Override
    public List<String> buscarDocumentosPdfPorCve(List<String> identificadores) throws Exception {
        if (identificadores.isEmpty()) {
            return List.of();
        }
        var condiciones = identificadores.stream().map(id -> Map.of(
                "key", CAMPO_TEXTO, "match", Map.of("text", id))).toList();
        var patrones = identificadores.stream().map(id -> Pattern.compile(
                "\\b" + Pattern.quote(id) + "\\b", Pattern.CASE_INSENSITIVE)).toList();
        var documentos = new LinkedHashSet<String>();
        JsonNode siguiente = null;
        do {
            Map<String, Object> cuerpo = new LinkedHashMap<>();
            cuerpo.put("limit", 256);
            cuerpo.put("with_payload", List.of("doc_id", CAMPO_TEXTO, "page"));
            cuerpo.put("with_vector", false);
            cuerpo.put("filter", Map.of(
                    "must", List.of(Map.of("key", "page", "range", Map.of("gte", 1))),
                    "should", condiciones));
            if (siguiente != null) {
                cuerpo.put("offset", siguiente);
            }
            JsonNode resultado = clienteHttp.enviarPostJson(
                    urlColeccion() + "/points/scroll?timeout=" + tiempoConsultaSegundos,
                    cuerpo, JsonNode.class).path("result");
            if (!resultado.path("points").isArray()) {
                throw new ExcepcionServicioExterno("Qdrant", "Respuesta inválida al buscar PDF por CVE");
            }
            for (JsonNode punto : resultado.path("points")) {
                JsonNode carga = punto.path("payload");
                String id = carga.path("doc_id").asText("");
                String texto = carga.path(CAMPO_TEXTO).asText("");
                if (carga.path("page").canConvertToInt() && carga.path("page").asInt() > 0
                        && !id.isBlank() && patrones.stream().anyMatch(patron -> patron.matcher(texto).find())) {
                    documentos.add(id);
                }
            }
            siguiente = resultado.path("next_page_offset");
        } while (!siguiente.isMissingNode() && !siguiente.isNull());
        return List.copyOf(documentos);
    }

    private Map<String, Object> prepararConsulta(
            Object consulta, int k, List<String> idsDocumentosPermitidos) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("query", consulta);
        cuerpo.put("limit", k);
        cuerpo.put("with_payload", true);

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
        }
        return cuerpo;
    }

    private List<FragmentoRecuperado> ejecutarConsulta(
            Map<String, Object> cuerpo, List<String> idsDocumentosPermitidos) throws Exception {
        JsonNode respuesta = clienteHttp.enviarPostJson(
                urlColeccion() + "/points/query?timeout=" + tiempoConsultaSegundos,
                cuerpo, JsonNode.class);
        return convertirResultados(respuesta.path("result").path("points"), idsDocumentosPermitidos);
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
        cargaUtil.put(CAMPO_TEXTO, fragmento.texto());
        return cargaUtil;
    }

    private List<FragmentoRecuperado> convertirResultados(
            JsonNode resultados, List<String> idsDocumentosPermitidos) {
        if (!resultados.isArray()) {
            throw new ExcepcionServicioExterno(
                    "Qdrant",
                    "Qdrant devolvió una respuesta de búsqueda inválida");
        }

        List<FragmentoRecuperado> fragmentos = new ArrayList<>();
        for (JsonNode punto : resultados) {
            JsonNode cargaUtil = punto.path("payload");
            JsonNode id = punto.path("id");
            JsonNode puntuacion = punto.path("score");
            JsonNode pagina = cargaUtil.path("page");
            JsonNode indice = cargaUtil.path("chunk_index");
            JsonNode texto = cargaUtil.path(CAMPO_TEXTO);
            String idDocumento = cargaUtil.path("doc_id").textValue();
            String nombreFuente = cargaUtil.path("source_name").textValue();
            if (!(id.isTextual() || id.isIntegralNumber()) || id.asText().isBlank()
                    || idDocumento == null || idDocumento.isBlank()
                    || !puntuacion.isNumber() || !Double.isFinite(puntuacion.asDouble())
                    || !tieneProcedenciaValida(pagina, nombreFuente)
                    || !esEnteroDesde(indice, 0)
                    || !texto.isTextual()) {
                throw new ExcepcionServicioExterno("Qdrant",
                        "Qdrant devolvió un punto con identidad, puntuación o procedencia inválida");
            }
            if (idsDocumentosPermitidos != null && !idsDocumentosPermitidos.isEmpty()
                    && !idsDocumentosPermitidos.contains(idDocumento)) {
                throw new ExcepcionServicioExterno("Qdrant", "Qdrant devolvió un punto fuera del filtro documental");
            }
            if (nombreFuente == null || nombreFuente.isBlank()) {
                nombreFuente = idDocumento;
            }
            fragmentos.add(new FragmentoRecuperado(
                    id.asText(),
                    idDocumento,
                    nombreFuente,
                    pagina.isNull() ? null : pagina.asInt(),
                    indice.asInt(),
                    enteroONulo(cargaUtil, "char_start"),
                    enteroONulo(cargaUtil, "char_end"),
                    puntuacion.asDouble(),
                    texto.textValue()));
        }
        return List.copyOf(fragmentos);
    }

    private boolean tieneProcedenciaValida(JsonNode pagina, String referencia) {
        return esEnteroDesde(pagina, 1)
                || (pagina.isNull() && referencia != null && !referencia.isBlank());
    }

    private Integer enteroONulo(JsonNode nodo, String campo) {
        JsonNode valor = nodo.path(campo);
        return esEnteroDesde(valor, 0) ? valor.asInt() : null;
    }

    private static boolean esEnteroDesde(JsonNode nodo, int minimo) {
        return nodo.isIntegralNumber() && nodo.canConvertToInt() && nodo.asInt() >= minimo;
    }
}
