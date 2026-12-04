package com.rag.dominio.ciberseguridad;

import java.util.Comparator;
import java.util.Objects;
import java.util.function.Predicate;

/** Requisito exacto o rango finito cuyo orden de versiones se proporciona explícitamente. */
public class RequisitoVersion {

    private Predicate<String> verificador;

    public RequisitoVersion(String versionEsperada) {
        validarVersion(versionEsperada);
        this.verificador = versionEsperada::equals;
    }

    public RequisitoVersion(
            String limiteInferior,
            boolean incluirInferior,
            String limiteSuperior,
            boolean incluirSuperior,
            Comparator<String> comparador) {
        validarVersion(limiteInferior);
        validarVersion(limiteSuperior);
        Objects.requireNonNull(comparador, "El comparador de versiones es obligatorio");
        int orden = comparador.compare(limiteInferior, limiteSuperior);
        if (orden > 0 || (orden == 0 && !(incluirInferior && incluirSuperior))) {
            throw new IllegalArgumentException("El rango de versiones debe contener algún valor");
        }

        this.verificador = version -> {
            int respectoInferior = comparador.compare(version, limiteInferior);
            int respectoSuperior = comparador.compare(version, limiteSuperior);
            boolean cumpleInferior = respectoInferior > 0 || (respectoInferior == 0 && incluirInferior);
            boolean cumpleSuperior = respectoSuperior < 0 || (respectoSuperior == 0 && incluirSuperior);
            return cumpleInferior && cumpleSuperior;
        };
    }

    public boolean cumple(String version) {
        validarVersion(version);
        return verificador.test(version);
    }

    private void validarVersion(String version) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("La versión no puede ser nula ni estar vacía");
        }
    }
}
