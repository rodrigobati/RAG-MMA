package com.rag.dominio.ciberseguridad;

import java.util.Objects;

public class CondicionPresencia implements Condicion {

    private Software software;

    public CondicionPresencia(Software software) {
        this.software = Objects.requireNonNull(software, "El Software es obligatorio");
    }

    @Override
    public TipoCondicion tipo() {
        return TipoCondicion.PRESENCIA;
    }

    @Override
    public ResultadoVerificacion verificar(Contexto contexto) {
        return contexto.verificarPresencia(software);
    }
}
