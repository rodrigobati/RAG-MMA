package com.rag.dominio.ciberseguridad;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Evaluación documental de las condiciones requeridas; no representa una reproducción experimental. */
public class Vulnerabilidad {

    private List<Condicion> condiciones;
    private List<Prueba> pruebasAsociadas;

    public Vulnerabilidad(Collection<? extends Condicion> condiciones) {
        this(condiciones, List.of());
    }

    public Vulnerabilidad(
            Collection<? extends Condicion> condiciones,
            Collection<? extends Prueba> pruebasAsociadas) {
        List<Condicion> copia = new ArrayList<>(condiciones);
        copia.sort(Comparator.comparing(Condicion::tipo));
        this.condiciones = List.copyOf(copia);
        this.pruebasAsociadas = List.copyOf(pruebasAsociadas);
    }

    public List<Prueba> seleccionarPruebasPara(Contexto contexto) {
        Objects.requireNonNull(contexto, "El contexto es obligatorio");
        return pruebasAsociadas.stream()
                .filter(prueba -> prueba.evaluarPertinencia(contexto) == ResultadoVerificacion.CUMPLE)
                .toList();
    }

    public Aplicabilidad evaluarAplicabilidad(Contexto contexto) {
        Objects.requireNonNull(contexto, "El contexto es obligatorio");
        if (condiciones.isEmpty()) {
            return Aplicabilidad.INDETERMINADA;
        }

        boolean hayInformacionDesconocida = false;
        for (Condicion condicion : condiciones) {
            ResultadoVerificacion resultado = contexto.verificar(condicion);
            if (resultado == ResultadoVerificacion.NO_CUMPLE) {
                return Aplicabilidad.NO_APLICA;
            }
            if (resultado == ResultadoVerificacion.DESCONOCIDO) {
                hayInformacionDesconocida = true;
            }
        }
        return hayInformacionDesconocida ? Aplicabilidad.INDETERMINADA : Aplicabilidad.APLICA;
    }
}
