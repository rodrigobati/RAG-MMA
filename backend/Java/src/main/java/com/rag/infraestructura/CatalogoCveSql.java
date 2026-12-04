package com.rag.infraestructura;

import com.rag.aplicacion.modelo.ConsultaCve;
import com.rag.aplicacion.modelo.DatosCve;
import com.rag.aplicacion.modelo.FichaCve;
import com.rag.aplicacion.puerto.CatalogoCve;
import com.rag.error.ExcepcionServicioExterno;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Catálogo SQL persistente, aislado por colección documental. No genera SQL a partir de un LLM. */
public class CatalogoCveSql implements CatalogoCve {
    private String url;
    private String coleccion;

    public CatalogoCveSql(String url, String coleccion) {
        this.url = url;
        this.coleccion = coleccion;
    }

    private Connection conectar() throws SQLException {
        Connection conexion = DriverManager.getConnection(url, "sa", "");
        try (var sentencia = conexion.createStatement()) {
            sentencia.execute("""
                    CREATE TABLE IF NOT EXISTS fichas_cve (
                        coleccion VARCHAR NOT NULL, id_documento VARCHAR NOT NULL,
                        cve VARCHAR NOT NULL, referencia VARCHAR NOT NULL,
                        publicacion TIMESTAMP, modificacion TIMESTAMP,
                        PRIMARY KEY (coleccion, id_documento))
                    """);
        } catch (SQLException excepcion) {
            conexion.close();
            throw excepcion;
        }
        return conexion;
    }

    @Override
    public void guardar(FichaCve ficha) {
        try (var conexion = conectar(); var sentencia = conexion.prepareStatement("""
                MERGE INTO fichas_cve (coleccion, id_documento, cve, referencia, publicacion, modificacion)
                KEY (coleccion, id_documento) VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            sentencia.setString(1, coleccion);
            sentencia.setString(2, ficha.idDocumento());
            sentencia.setString(3, ficha.datos().identificador());
            sentencia.setString(4, ficha.referencia());
            sentencia.setObject(5, ficha.datos().publicacion());
            sentencia.setObject(6, ficha.datos().modificacion());
            sentencia.executeUpdate();
        } catch (SQLException excepcion) {
            throw new ExcepcionServicioExterno("Catálogo CVE", "No se pudo guardar la ficha CVE", excepcion);
        }
    }

    @Override
    public void eliminarPorDocumento(String idDocumento) {
        try (var conexion = conectar(); var sentencia = conexion.prepareStatement(
                "DELETE FROM fichas_cve WHERE coleccion = ? AND id_documento = ?")) {
            sentencia.setString(1, coleccion);
            sentencia.setString(2, idDocumento);
            sentencia.executeUpdate();
        } catch (SQLException excepcion) {
            throw new ExcepcionServicioExterno("Catálogo CVE", "No se pudo retirar la ficha CVE", excepcion);
        }
    }

    @Override
    public List<FichaCve> buscar(ConsultaCve consulta) {
        String campo = consulta.modificacion() ? "modificacion" : "publicacion";
        StringBuilder sql = new StringBuilder("SELECT * FROM fichas_cve WHERE coleccion = ?");
        List<Object> parametros = new ArrayList<>();
        parametros.add(coleccion);
        if (!consulta.idsCve().isEmpty()) {
            sql.append(" AND cve IN (").append(String.join(",", Collections.nCopies(consulta.idsCve().size(), "?")))
                    .append(")");
            parametros.addAll(consulta.idsCve());
        }
        if (consulta.desde() != null) {
            sql.append(" AND ").append(campo).append(" >= ?");
            parametros.add(consulta.desde().atStartOfDay());
        }
        if (consulta.hasta() != null) {
            sql.append(" AND ").append(campo).append(" < ?");
            parametros.add(consulta.hasta().atStartOfDay());
        }
        sql.append(" ORDER BY ").append(campo).append(consulta.descendente() ? " DESC" : " ASC")
                .append(" NULLS LAST, cve, id_documento");
        try (var conexion = conectar(); var sentencia = conexion.prepareStatement(sql.toString())) {
            for (int i = 0; i < parametros.size(); i++) {
                sentencia.setObject(i + 1, parametros.get(i));
            }
            try (var filas = sentencia.executeQuery()) {
                List<FichaCve> fichas = new ArrayList<>();
                while (filas.next()) {
                    fichas.add(new FichaCve(filas.getString("id_documento"), filas.getString("referencia"),
                            new DatosCve(filas.getString("cve"),
                                    filas.getObject("publicacion", LocalDateTime.class),
                                    filas.getObject("modificacion", LocalDateTime.class))));
                }
                return List.copyOf(fichas);
            }
        } catch (SQLException excepcion) {
            throw new ExcepcionServicioExterno("Catálogo CVE", "No se pudo consultar el catálogo CVE", excepcion);
        }
    }
}
