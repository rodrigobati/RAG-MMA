package com.rag.infraestructura.nvd;

import com.fasterxml.jackson.databind.JsonNode;
import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.modelo.DatosCve;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.infraestructura.ClienteHttp;
import okhttp3.HttpUrl;

import java.util.Objects;
import java.util.Optional;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/** Adapta la consulta de un CVE de NVD a un documento con procedencia. */
public class FuenteNvd implements Fuente {

    private ClienteHttp clienteHttp;
    private HttpUrl urlApi;

    public FuenteNvd(ClienteHttp clienteHttp, String urlApi) {
        this.clienteHttp = Objects.requireNonNull(clienteHttp);
        this.urlApi = HttpUrl.get(urlApi);
    }

    @Override
    public Optional<DocumentoFuente> obtenerDocumento(String identificador) throws Exception {
        if (identificador == null || !identificador.matches("CVE-[0-9]{4}-[0-9]{4,}")) {
            throw new IllegalArgumentException("NVD requiere un identificador CVE válido");
        }

        String url = urlApi.newBuilder()
                .setQueryParameter("cveIds", identificador)
                .build().toString();
        JsonNode respuesta = clienteHttp.obtenerJson(url, JsonNode.class);
        if (respuesta == null || !respuesta.isObject()) {
            throw respuestaInvalida();
        }

        JsonNode total = respuesta.path("totalResults");
        JsonNode registros = respuesta.path("vulnerabilities");
        if (!total.isIntegralNumber() || !total.canConvertToInt() || !registros.isArray()) {
            throw respuestaInvalida();
        }
        if (total.intValue() == 0 && registros.isEmpty()) {
            return Optional.empty();
        }
        if (total.intValue() != 1 || registros.size() != 1) {
            throw respuestaInvalida();
        }

        JsonNode registro = registros.get(0).path("cve");
        if (!registro.isObject() || !identificador.equals(registro.path("id").asText())) {
            throw respuestaInvalida();
        }

        return Optional.of(new DocumentoFuente(
                identificador,
                registro.toPrettyString(),
                "https://nvd.nist.gov/vuln/detail/" + identificador,
                new DatosCve(identificador, leerFecha(registro, "published"), leerFecha(registro, "lastModified"))));
    }

    private LocalDateTime leerFecha(JsonNode registro, String campo) {
        JsonNode valor = registro.path(campo);
        if (valor.isMissingNode() || valor.isNull()) {
            return null;
        }
        if (!valor.isTextual()) {
            throw respuestaInvalida();
        }
        try {
            return LocalDateTime.parse(valor.textValue());
        } catch (DateTimeParseException excepcion) {
            throw respuestaInvalida();
        }
    }

    private ExcepcionServicioExterno respuestaInvalida() {
        return new ExcepcionServicioExterno("NVD",
                "La respuesta de NVD no corresponde al documento solicitado");
    }
}
