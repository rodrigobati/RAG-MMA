package com.rag.aplicacion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.modelo.ClasificacionConsulta;
import com.rag.aplicacion.modelo.RespuestaGenerada;
import com.rag.aplicacion.modelo.TipoConsulta;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioClasificacionConsultas {

    @Mock
    private ModeloLenguaje modeloLenguaje;

    private ServicioClasificacionConsultas servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioClasificacionConsultas(
                modeloLenguaje,
                new ObjectMapper());
    }

    @Test
    void interpretaUnaClasificacionJsonCompleta() throws Exception {
        responder("""
                ```json
                {"tipo":"SEMANTICA","razonamiento":"Requiere contexto","confianza":0.87}
                ```
                """);

        ClasificacionConsulta resultado = servicio.clasificar(
                "¿Cómo pelea Topuria?");

        assertEquals(TipoConsulta.SEMANTICA, resultado.tipo());
        assertEquals("Requiere contexto", resultado.razonamiento());
        assertEquals(0.87, resultado.confianza());
    }

    @Test
    void completaLosValoresOpcionalesDelJson() throws Exception {
        responder("{\"tipo\":\"ESTRUCTURADA\"}");

        ClasificacionConsulta resultado = servicio.clasificar(null);

        assertEquals(TipoConsulta.ESTRUCTURADA, resultado.tipo());
        assertEquals("", resultado.razonamiento());
        assertEquals(0.8, resultado.confianza());
    }

    @Test
    void ajustaUnaConsultaConFiltroAConsultaEstructurada() throws Exception {
        responder("""
                {"tipo":"SEMANTICA","razonamiento":"inicial","confianza":0.4}
                """);

        ClasificacionConsulta resultado = servicio.clasificar(
                "Luchadores con más de 20 victorias");

        assertEquals(TipoConsulta.ESTRUCTURADA, resultado.tipo());
        assertEquals(0.9, resultado.confianza());
    }

    @Test
    void ajustaAnalisisConFiltroAlTipoCombinado() throws Exception {
        responder("""
                {"tipo":"SEMANTICA","razonamiento":"inicial","confianza":0.5}
                """);

        ClasificacionConsulta resultado = servicio.clasificar(
                "Analiza las fortalezas de los peleadores de peso pluma");

        assertEquals(TipoConsulta.ESTRUCTURADA_SEMANTICA, resultado.tipo());
        assertEquals(0.95, resultado.confianza());
    }

    @Test
    void conservaElTipoCombinadoYaDeterminado() throws Exception {
        responder("""
                {"tipo":"ESTRUCTURADA_SEMANTICA","razonamiento":"correcto","confianza":0.98}
                """);

        ClasificacionConsulta resultado = servicio.clasificar(
                "Compara la estrategia de los georgianos");

        assertEquals(TipoConsulta.ESTRUCTURADA_SEMANTICA, resultado.tipo());
        assertEquals(0.98, resultado.confianza());
    }

    @Test
    void recuperaClasificacionEstructuradaDeUnaRespuestaNoJson() throws Exception {
        responder("La pregunta consulta cuántos nacieron después de 1990");

        ClasificacionConsulta resultado = servicio.clasificar("consulta general");

        assertEquals(TipoConsulta.ESTRUCTURADA, resultado.tipo());
        assertEquals(0.7, resultado.confianza());
    }

    @Test
    void usaClasificacionSemanticaAnteUnaRespuestaNoInterpretable() throws Exception {
        responder("respuesta completamente desconocida");

        ClasificacionConsulta resultado = servicio.clasificar("consulta general");

        assertEquals(TipoConsulta.SEMANTICA, resultado.tipo());
        assertEquals(0.6, resultado.confianza());
    }

    @Test
    void usaRespuestaSeguraCuandoFallaElModelo() throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenThrow(new IllegalStateException("modelo caído"));

        ClasificacionConsulta resultado = servicio.clasificar("consulta");

        assertEquals(TipoConsulta.SEMANTICA, resultado.tipo());
        assertEquals(0.5, resultado.confianza());
        assertTrue(resultado.razonamiento().contains("Error"));
    }

    private void responder(String contenido) throws Exception {
        when(modeloLenguaje.generarRespuesta(anyString()))
                .thenReturn(new RespuestaGenerada(contenido));
    }
}
