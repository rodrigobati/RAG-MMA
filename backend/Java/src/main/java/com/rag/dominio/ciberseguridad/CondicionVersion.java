package com.rag.dominio.ciberseguridad;

import java.util.Objects;

public class CondicionVersion implements Condicion {

    private Software software;
    private RequisitoVersion requisito;

    public CondicionVersion(Software software, RequisitoVersion requisito) {
        this.software = Objects.requireNonNull(software, "El Software es obligatorio");
        this.requisito = Objects.requireNonNull(requisito, "El requisito de versión es obligatorio");
    }

    @Override
    public TipoCondicion tipo() {
        return TipoCondicion.VERSION;
    }

    @Override
    public ResultadoVerificacion verificar(Contexto contexto) {
        return contexto.verificarVersion(software, requisito);
    }
}
