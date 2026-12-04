package com.rag.aplicacion.modelo;

import lombok.Getter;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.util.List;

@Getter
@Accessors(fluent = true)
public class ConsultaCve {
    private List<String> idsCve;
    private boolean modificacion;
    private LocalDate desde;
    private LocalDate hasta;
    private boolean conteo;
    private boolean interpretada;
    private boolean descendente;

    /** Intervalo de días [desde, hasta); límites ausentes no restringen. */
    public ConsultaCve(List<String> idsCve, boolean modificacion, LocalDate desde, LocalDate hasta,
            boolean conteo, boolean interpretada, boolean descendente) {
        this.idsCve = List.copyOf(idsCve);
        this.modificacion = modificacion;
        this.desde = desde;
        this.hasta = hasta;
        this.conteo = conteo;
        this.interpretada = interpretada;
        this.descendente = descendente;
    }
}
