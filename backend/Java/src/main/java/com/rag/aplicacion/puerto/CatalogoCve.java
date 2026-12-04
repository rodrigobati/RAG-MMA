package com.rag.aplicacion.puerto;

import com.rag.aplicacion.modelo.ConsultaCve;
import com.rag.aplicacion.modelo.FichaCve;
import java.util.List;

public interface CatalogoCve {
    void guardar(FichaCve ficha);
    void eliminarPorDocumento(String idDocumento);
    List<FichaCve> buscar(ConsultaCve consulta);
}
