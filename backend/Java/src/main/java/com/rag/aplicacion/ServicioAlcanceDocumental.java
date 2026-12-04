package com.rag.aplicacion;

import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ConsultaCve;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.CatalogoCve;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;

/** Resuelve las fuentes de una consulta semántica por CVE, sin aplicar filtros SQL. */
@Service
public class ServicioAlcanceDocumental {
    private InterpreteConsultasCve interprete;
    private CatalogoCve catalogo;
    private AlmacenDocumental almacen;

    public ServicioAlcanceDocumental(InterpreteConsultasCve interprete, CatalogoCve catalogo,
            AlmacenDocumental almacen) {
        this.interprete = interprete;
        this.catalogo = catalogo;
        this.almacen = almacen;
    }

    public AlcanceDocumental resolver(String pregunta) throws Exception {
        var identificadores = interprete.identificadores(pregunta);
        if (identificadores.isEmpty()) {
            return AlcanceDocumental.SIN_RESTRICCION;
        }
        var consulta = new ConsultaCve(identificadores, false, null, null, false, true, false);
        var ids = new LinkedHashSet<String>();
        catalogo.buscar(consulta).forEach(ficha -> ids.add(ficha.idDocumento()));
        ids.addAll(almacen.buscarDocumentosPdfPorCve(identificadores));
        return ids.isEmpty() ? AlcanceDocumental.SIN_COINCIDENCIAS
                : AlcanceDocumental.soloDocumentos(List.copyOf(ids));
    }
}
