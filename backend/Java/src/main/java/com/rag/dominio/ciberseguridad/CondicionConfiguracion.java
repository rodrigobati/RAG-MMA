package com.rag.dominio.ciberseguridad;

import java.util.Objects;

public class CondicionConfiguracion implements Condicion {

    private Software software;
    private RequisitoConfiguracion requisito;

    public CondicionConfiguracion(Software software, RequisitoConfiguracion requisito) {
        this.software = Objects.requireNonNull(software, "El Software es obligatorio");
        this.requisito = Objects.requireNonNull(requisito, "El requisito de configuración es obligatorio");
    }

    @Override
    public TipoCondicion tipo() {
        return TipoCondicion.CONFIGURACION;
    }

    @Override
    public ResultadoVerificacion verificar(Contexto contexto) {
        return contexto.verificarConfiguracion(software, requisito);
    }
}
