package com.rag.aplicacion;

import com.rag.aplicacion.modelo.TipoConsulta;
import org.springframework.stereotype.Service;

@Service
public class ServicioClasificacionConsultas {
    private InterpreteConsultasCve interprete;

    public ServicioClasificacionConsultas(InterpreteConsultasCve interprete) {
        this.interprete = interprete;
    }

    public TipoConsulta clasificar(String pregunta) {
        if (!interprete.solicitaDatos(pregunta)) {
            return TipoConsulta.SEMANTICA;
        }
        return interprete.solicitaAnalisis(pregunta)
                ? TipoConsulta.ESTRUCTURADA_SEMANTICA : TipoConsulta.ESTRUCTURADA;
    }
}
