package com.rag.aplicacion;

import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.TipoConsulta;
import com.rag.dto.RespuestaConsulta;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OrquestadorConsultas {
    private ServicioClasificacionConsultas clasificador;
    private ServicioConsultaDocumental documental;
    private ServicioConsultasEstructuradas estructurado;
    private ServicioAlcanceDocumental alcanceDocumental;

    public OrquestadorConsultas(ServicioClasificacionConsultas clasificador,
            ServicioConsultaDocumental documental, ServicioConsultasEstructuradas estructurado,
            ServicioAlcanceDocumental alcanceDocumental) {
        this.clasificador = clasificador;
        this.documental = documental;
        this.estructurado = estructurado;
        this.alcanceDocumental = alcanceDocumental;
    }

    public RespuestaConsulta procesarConsulta(String pregunta, int k) throws Exception {
        return procesarConsulta(pregunta, k, null, null);
    }

    public RespuestaConsulta procesarConsulta(String pregunta, int k, TipoConsulta tipoSolicitado,
            ModoRecuperacion modo) throws Exception {
        TipoConsulta tipo = tipoSolicitado == null ? clasificador.clasificar(pregunta) : tipoSolicitado;
        if (tipo == TipoConsulta.SEMANTICA) {
            return conTipo(consultarDocumentos(pregunta, k, alcanceDocumental.resolver(pregunta), modo), tipo);
        }
        var datos = estructurado.consultar(pregunta);
        if (tipo == TipoConsulta.ESTRUCTURADA || !datos.interpretada() || datos.idsDocumentos().isEmpty()) {
            return new RespuestaConsulta(datos.respuesta(), List.of(), null, tipo);
        }
        var respuesta = consultarDocumentos(pregunta, k, AlcanceDocumental.soloDocumentos(datos.idsDocumentos()), modo);
        return new RespuestaConsulta("Datos estructurados:\n" + datos.respuesta()
                + "\n\nExplicación documental:\n" + respuesta.respuesta(),
                respuesta.citas(), respuesta.recuperacion(), tipo);
    }

    private RespuestaConsulta consultarDocumentos(String pregunta, int k, AlcanceDocumental alcance,
            ModoRecuperacion modo) throws Exception {
        if (modo == null && alcance == AlcanceDocumental.SIN_RESTRICCION) {
            return documental.consultar(pregunta, k);
        }
        return documental.consultar(pregunta, k, alcance, modo);
    }

    private RespuestaConsulta conTipo(RespuestaConsulta respuesta, TipoConsulta tipo) {
        return new RespuestaConsulta(respuesta.respuesta(), respuesta.citas(), respuesta.recuperacion(), tipo);
    }
}
