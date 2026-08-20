package com.rag.dominio;

import java.util.Objects;
import java.util.stream.Stream;

public record RecordCombates(
        Integer victorias,
        Integer derrotas,
        Integer empates,
        Integer victoriasPorKo,
        Integer victoriasPorSumision,
        Integer victoriasPorDecision) {

    public RecordCombates {
        Stream.of(
                        victorias,
                        derrotas,
                        empates,
                        victoriasPorKo,
                        victoriasPorSumision,
                        victoriasPorDecision)
                .filter(Objects::nonNull)
                .filter(valor -> valor < 0)
                .findAny()
                .ifPresent(valor -> {
                    throw new IllegalArgumentException(
                            "Los valores del record no pueden ser negativos");
                });

        int victoriasDesglosadas = sumaDesglose(
                victoriasPorKo,
                victoriasPorSumision,
                victoriasPorDecision);
        if (victorias != null && victoriasDesglosadas > victorias) {
            throw new IllegalArgumentException(
                    "El desglose de victorias no puede superar el total");
        }
    }

    public static RecordCombates normalizado(
            Integer victorias,
            Integer derrotas,
            Integer empates,
            Integer victoriasPorKo,
            Integer victoriasPorSumision,
            Integer victoriasPorDecision) {
        Integer totalVictorias = victorias;
        boolean desgloseCompleto = Stream.of(
                        victoriasPorKo,
                        victoriasPorSumision,
                        victoriasPorDecision)
                .allMatch(Objects::nonNull);
        int totalDesglosado = sumaDesglose(
                victoriasPorKo,
                victoriasPorSumision,
                victoriasPorDecision);

        if (totalVictorias == null && desgloseCompleto) {
            totalVictorias = totalDesglosado;
        }
        if (totalVictorias != null && totalDesglosado > totalVictorias) {
            victoriasPorKo = null;
            victoriasPorSumision = null;
            victoriasPorDecision = null;
        }

        return new RecordCombates(
                totalVictorias,
                derrotas,
                empates,
                victoriasPorKo,
                victoriasPorSumision,
                victoriasPorDecision);
    }

    public int totalCombates() {
        return valorOZero(victorias)
                + valorOZero(derrotas)
                + valorOZero(empates);
    }

    public int victoriasDesglosadas() {
        return sumaDesglose(
                victoriasPorKo,
                victoriasPorSumision,
                victoriasPorDecision);
    }

    public boolean contieneResultados() {
        return victorias != null || derrotas != null || empates != null;
    }

    private static int sumaDesglose(
            Integer porKo,
            Integer porSumision,
            Integer porDecision) {
        return valorOZero(porKo)
                + valorOZero(porSumision)
                + valorOZero(porDecision);
    }

    private static int valorOZero(Integer valor) {
        return valor == null ? 0 : valor;
    }
}
