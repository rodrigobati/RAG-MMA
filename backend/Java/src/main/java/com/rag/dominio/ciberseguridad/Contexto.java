package com.rag.dominio.ciberseguridad;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Instantánea del conocimiento del escenario; una entrada ausente representa información desconocida. */
public class Contexto {

    private Map<Software, Boolean> presenciasConocidas;
    private Map<Software, String> versionesConocidas;
    private Map<Software, Map<String, String>> configuracionesConocidas;

    public Contexto(
            Map<Software, Boolean> presenciasConocidas,
            Map<Software, String> versionesConocidas,
            Map<Software, Map<String, String>> configuracionesConocidas) {
        this.presenciasConocidas = Map.copyOf(presenciasConocidas);
        this.versionesConocidas = Map.copyOf(versionesConocidas);
        this.versionesConocidas.values().forEach(version -> {
            if (version.isBlank()) {
                throw new IllegalArgumentException("Una versión conocida no puede estar vacía");
            }
        });
        Map<Software, Map<String, String>> copiaConfiguraciones = new HashMap<>();
        configuracionesConocidas.forEach((software, configuracion) -> {
            Map<String, String> copia = Map.copyOf(configuracion);
            if (copia.keySet().stream().anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("Una opción de configuración no puede estar vacía");
            }
            copiaConfiguraciones.put(software, copia);
        });
        this.configuracionesConocidas = Map.copyOf(copiaConfiguraciones);
    }

    public ResultadoVerificacion verificar(Condicion condicion) {
        Objects.requireNonNull(condicion, "La condición es obligatoria");
        return Objects.requireNonNull(condicion.verificar(this), "La condición debe devolver un resultado");
    }

    public ResultadoVerificacion verificarPresencia(Software software) {
        Boolean presente = presenciasConocidas.get(Objects.requireNonNull(software));
        if (presente == null) {
            return ResultadoVerificacion.DESCONOCIDO;
        }
        return presente ? ResultadoVerificacion.CUMPLE : ResultadoVerificacion.NO_CUMPLE;
    }

    public ResultadoVerificacion verificarVersion(Software software, RequisitoVersion requisito) {
        Objects.requireNonNull(software, "El Software es obligatorio");
        Objects.requireNonNull(requisito, "El requisito de versión es obligatorio");
        String version = versionesConocidas.get(software);
        if (version == null) {
            return ResultadoVerificacion.DESCONOCIDO;
        }
        return requisito.cumple(version) ? ResultadoVerificacion.CUMPLE : ResultadoVerificacion.NO_CUMPLE;
    }

    public ResultadoVerificacion verificarConfiguracion(Software software, RequisitoConfiguracion requisito) {
        Objects.requireNonNull(software, "El Software es obligatorio");
        Objects.requireNonNull(requisito, "El requisito de configuración es obligatorio");
        Map<String, String> configuracion = configuracionesConocidas.get(software);
        if (configuracion == null) {
            return ResultadoVerificacion.DESCONOCIDO;
        }
        String valor = configuracion.get(requisito.opcion());
        if (valor == null) {
            return ResultadoVerificacion.DESCONOCIDO;
        }
        return requisito.cumple(valor) ? ResultadoVerificacion.CUMPLE : ResultadoVerificacion.NO_CUMPLE;
    }
}
