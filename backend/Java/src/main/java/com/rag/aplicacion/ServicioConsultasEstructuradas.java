package com.rag.aplicacion;

import com.rag.aplicacion.modelo.ResultadoConsultaEstructurada;
import com.rag.aplicacion.puerto.CatalogoCve;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ServicioConsultasEstructuradas {
    private InterpreteConsultasCve interprete;
    private CatalogoCve catalogo;

    public ServicioConsultasEstructuradas(InterpreteConsultasCve interprete, CatalogoCve catalogo) {
        this.interprete = interprete;
        this.catalogo = catalogo;
    }

    public ResultadoConsultaEstructurada consultar(String pregunta) {
        var consulta = interprete.interpretar(pregunta);
        if (!consulta.interpretada()) {
            return new ResultadoConsultaEstructurada(
                    "No se pudo interpretar la consulta estructurada. Se admiten listados, conteos e "
                            + "identificadores CVE con fechas de publicación o modificación en formato AAAA-MM-DD o año. "
                            + "Ejemplo: ¿Qué CVE se publicaron después de 2021?", List.of(), false);
        }
        var fichas = catalogo.buscar(consulta);
        var ids = fichas.stream().map(ficha -> ficha.idDocumento()).distinct().toList();
        if (consulta.conteo()) {
            return new ResultadoConsultaEstructurada("CVE incorporadas que cumplen la consulta: "
                    + fichas.stream().map(ficha -> ficha.datos().identificador()).distinct().count() + ".", ids, true);
        }
        if (fichas.isEmpty()) {
            return new ResultadoConsultaEstructurada(
                    "No hay CVE incorporadas que coincidan con los criterios solicitados.", ids, true);
        }
        StringBuilder respuesta = new StringBuilder("Datos de las CVE incorporadas (fuente NVD), ordenados por ")
                .append(consulta.modificacion() ? "modificación" : "publicación")
                .append(consulta.descendente() ? " descendente:\n" : " ascendente:\n");
        for (var ficha : fichas) {
            var datos = ficha.datos();
            respuesta.append("\n- ").append(datos.identificador())
                    .append(" | publicación: ").append(datos.publicacion() == null ? "desconocida" : datos.publicacion())
                    .append(" | modificación: ").append(datos.modificacion() == null ? "desconocida" : datos.modificacion())
                    .append(" | fuente: ").append(ficha.referencia());
        }
        if (consulta.desde() == null && consulta.hasta() == null) {
            var presentes = fichas.stream().map(ficha -> ficha.datos().identificador()).toList();
            consulta.idsCve().stream().filter(id -> !presentes.contains(id))
                    .forEach(id -> respuesta.append("\n- Sin datos incorporados para ").append(id).append('.'));
        }
        return new ResultadoConsultaEstructurada(respuesta.toString(), ids, true);
    }

}
