package com.rag.aplicacion;

import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.ClasificacionConsulta;
import com.rag.dto.RespuestaConsulta;
import com.rag.aplicacion.modelo.ResultadoConsultaEstructurada;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrquestadorConsultas {

    private final ServicioClasificacionConsultas clasificadorConsultas;
    private final ServicioConsultaDocumental servicioDocumental;
    private final ServicioConsultasEstructuradas servicioEstructurado;

    public RespuestaConsulta procesarConsulta(String pregunta, int k) throws Exception {
        System.out.println("\n========================================");
        System.out.println("=== ORQUESTADOR RAG ADAPTATIVO ===");
        System.out.println("========================================");
        System.out.println("Pregunta: " + pregunta);
        System.out.println("K solicitado: " + k);

        ClasificacionConsulta clasificacion =
                clasificadorConsultas.clasificar(pregunta);

        System.out.println("\n--- DECISIÓN DE ESTRATEGIA ---");
        System.out.println("Tipo de consulta: " + clasificacion.tipo());
        System.out.println("Razonamiento: " + clasificacion.razonamiento());
        System.out.println(
                "Confianza: "
                        + String.format("%.2f", clasificacion.confianza()));
        System.out.println("-------------------------------");

        RespuestaConsulta respuesta;
        switch (clasificacion.tipo()) {
            case ESTRUCTURADA:
                respuesta = ejecutarConsultaEstructurada(pregunta);
                break;

            case SEMANTICA:
                respuesta = ejecutarConsultaSemantica(pregunta, k);
                break;

            case ESTRUCTURADA_SEMANTICA:
                respuesta = ejecutarConsultaEstructuradaSemantica(pregunta, k);
                break;

            default:
                System.out.println(
                        "Tipo desconocido; se usa SEMANTICA de forma predeterminada");
                respuesta = ejecutarConsultaSemantica(pregunta, k);
        }

        System.out.println("\n========================================");
        System.out.println("=== RESPUESTA COMPLETADA ===");
        System.out.println("========================================\n");
        return respuesta;
    }

    private RespuestaConsulta ejecutarConsultaSemantica(
            String pregunta,
            int k) throws Exception {
        System.out.println(
                "\nEjecutando consulta documental...");
        try {
            return servicioDocumental.consultar(pregunta, k);
        } catch (Exception excepcion) {
            System.err.println(
                    "Error en búsqueda semántica: "
                            + excepcion.getMessage());
            throw excepcion;
        }
    }

    private RespuestaConsulta ejecutarConsultaEstructurada(String pregunta) {
        System.out.println(
                "\nEjecutando consulta ESTRUCTURADA (SQL)...");

        String respuestaEstructurada =
                servicioEstructurado.ejecutarConsultaEstructurada(pregunta);

        return new RespuestaConsulta(respuestaEstructurada, List.of());
    }

    private RespuestaConsulta ejecutarConsultaEstructuradaSemantica(
            String pregunta,
            int k) throws Exception {
        System.out.println(
                "\nEjecutando consulta ESTRUCTURADA-SEMÁNTICA (SQL + RAG)...");

        try {
            ResultadoConsultaEstructurada resultadoEstructurado =
                    servicioEstructurado
                            .ejecutarConsultaEstructuradaConCoincidencias(
                                    pregunta);

            if (!resultadoEstructurado.interpretada()) {
                System.out.println(
                        "La consulta estructurada no se pudo interpretar; "
                                + "se usa búsqueda semántica sin filtro");
                return servicioDocumental.consultar(pregunta, k);
            }

            if (resultadoEstructurado.idsDocumentos().isEmpty()) {
                System.out.println(
                        "La consulta estructurada no encontró luchadores; "
                                + "se omite la recuperación documental");
                return new RespuestaConsulta(
                        resultadoEstructurado.respuesta(),
                        List.of());
            }

            System.out.println(
                    "IDs de documentos habilitados por PostgreSQL: "
                            + resultadoEstructurado.idsDocumentos());

            RespuestaConsulta respuestaSemantica =
                    servicioDocumental.consultar(
                            pregunta,
                            k,
                            AlcanceDocumental.soloDocumentos(resultadoEstructurado.idsDocumentos()));

            String respuestaCombinada = combinarResultados(
                    resultadoEstructurado.respuesta(),
                    respuestaSemantica.respuesta());

            return new RespuestaConsulta(
                    respuestaCombinada,
                    respuestaSemantica.citas(),
                    respuestaSemantica.recuperacion());
        } catch (Exception excepcion) {
            System.err.println(
                    "Error en consulta estructurada-semántica: "
                            + excepcion.getMessage());
            throw excepcion;
        }
    }

    private String combinarResultados(
            String datosEstructurados,
            String respuestaSemantica) {
        StringBuilder combinacion = new StringBuilder();

        combinacion.append("=== DATOS ESTRUCTURADOS ===\n\n");
        combinacion.append(datosEstructurados);
        combinacion.append("\n\n");
        combinacion.append("=== ANÁLISIS CONTEXTUAL ===\n\n");
        combinacion.append(respuestaSemantica);

        return combinacion.toString();
    }
}
