package com.rag.aplicacion.puerto;

import com.rag.aplicacion.modelo.DocumentoFuente;

import java.util.Optional;

/** Obtiene documentos de un origen sin decidir su indexación. */
public interface Fuente {

    /**
     * El identificador pertenece a la fuente. La ausencia se expresa con Optional vacío;
     * los fallos de comunicación o interpretación se informan mediante excepciones.
     */
    Optional<DocumentoFuente> obtenerDocumento(String identificador) throws Exception;
}
