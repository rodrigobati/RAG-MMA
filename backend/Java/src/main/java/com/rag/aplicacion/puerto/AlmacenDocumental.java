package com.rag.aplicacion.puerto;

import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.FragmentoVectorizado;

import java.util.List;

public interface AlmacenDocumental {
    void inicializar() throws Exception;

    void guardar(List<FragmentoVectorizado> fragmentos)
            throws Exception;

    void eliminarPorIdDocumento(String idDocumento)
            throws Exception;

    List<FragmentoRecuperado> buscar(
            float[] vectorConsulta,
            int cantidad,
            List<String> idsDocumentosPermitidos) throws Exception;

    List<FragmentoRecuperado> buscarLexico(
            String pregunta,
            int cantidad,
            List<String> idsDocumentosPermitidos) throws Exception;

    /** IDs de PDF con al menos una mención literal de los CVE solicitados. */
    List<String> buscarDocumentosPdfPorCve(List<String> identificadores) throws Exception;
}
