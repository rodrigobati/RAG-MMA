package com.rag.infraestructura;

import com.rag.error.ExcepcionServicioExterno;
import com.rag.infraestructura.vectores.dto.RespuestaVectores;
import com.rag.infraestructura.vectores.dto.SolicitudVectores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaClienteVectoresSemanticos {

    @Mock
    private ClienteHttp clienteHttp;

    private ClienteVectoresSemanticos cliente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteVectoresSemanticos(
                "http://vectores:9000/generar-vectores",
                clienteHttp);
    }

    @Test
    void convierteLaRespuestaEnVectoresPrimitivos() throws Exception {
        when(clienteHttp.enviarPostJson(
                eq("http://vectores:9000/generar-vectores"),
                any(SolicitudVectores.class),
                eq(RespuestaVectores.class)))
                .thenReturn(new RespuestaVectores(List.of(
                        List.of(1.0f, 2.0f, 3.0f),
                        List.of(4.0f, 5.0f, 6.0f))));
        List<String> textos = List.of("x".repeat(120), "segundo");

        List<float[]> resultado = cliente.generarVectores(textos);

        assertEquals(2, resultado.size());
        assertArrayEquals(new float[]{1.0f, 2.0f, 3.0f}, resultado.get(0));
        assertArrayEquals(new float[]{4.0f, 5.0f, 6.0f}, resultado.get(1));
        ArgumentCaptor<SolicitudVectores> solicitud =
                ArgumentCaptor.forClass(SolicitudVectores.class);
        verify(clienteHttp).enviarPostJson(
                eq("http://vectores:9000/generar-vectores"),
                solicitud.capture(),
                eq(RespuestaVectores.class));
        assertEquals(textos, solicitud.getValue().textos());
    }

    @Test
    void admiteUnLoteVacio() throws Exception {
        when(clienteHttp.enviarPostJson(
                any(),
                any(SolicitudVectores.class),
                eq(RespuestaVectores.class)))
                .thenReturn(new RespuestaVectores(List.of()));

        assertTrue(cliente.generarVectores(List.of()).isEmpty());
    }

    @Test
    void generaUnSoloVector() throws Exception {
        when(clienteHttp.enviarPostJson(
                any(),
                any(SolicitudVectores.class),
                eq(RespuestaVectores.class)))
                .thenReturn(new RespuestaVectores(
                        List.of(List.of(0.1f, 0.2f))));

        float[] resultado = cliente.generarVector("consulta");

        assertArrayEquals(new float[]{0.1f, 0.2f}, resultado);
    }

    @Test
    void unaConsultaSinVectorEsUnFalloDelProveedor() throws Exception {
        when(clienteHttp.enviarPostJson(any(), any(SolicitudVectores.class), eq(RespuestaVectores.class)))
                .thenReturn(new RespuestaVectores(List.of()));

        assertThrows(ExcepcionServicioExterno.class, () -> cliente.generarVector("consulta"));
    }
}
