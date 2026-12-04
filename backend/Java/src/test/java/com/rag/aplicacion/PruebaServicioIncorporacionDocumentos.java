package com.rag.aplicacion;

import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.modelo.ParametrosIngesta;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.error.ExcepcionServicioExterno;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PruebaServicioIncorporacionDocumentos {

    @Mock
    private Fuente fuente;
    @Mock
    private ServicioIngesta ingesta;

    @Test
    void unaUnidadAusenteNoModificaElAlmacen() throws Exception {
        when(fuente.obtenerDocumento("aviso")).thenReturn(Optional.empty());

        assertTrue(new ServicioIncorporacionDocumentos(fuente, ingesta).incorporar("aviso").isEmpty());
        verifyNoInteractions(ingesta);
    }

    @Test
    void unFalloDeLaFuenteSePropagaSinComenzarLaIngesta() throws Exception {
        ExcepcionServicioExterno causa = new ExcepcionServicioExterno("fuente", "fallo simulado");
        when(fuente.obtenerDocumento("aviso")).thenThrow(causa);

        assertSame(causa, assertThrows(ExcepcionServicioExterno.class,
                () -> new ServicioIncorporacionDocumentos(fuente, ingesta).incorporar("aviso")));
        verifyNoInteractions(ingesta);
    }

    @Test
    void noInformaExitoCuandoFallaLaIngesta() throws Exception {
        DocumentoFuente documento = new DocumentoFuente("aviso", "contenido", "fuente:aviso");
        when(fuente.obtenerDocumento("aviso")).thenReturn(Optional.of(documento));
        IllegalStateException causa = new IllegalStateException("fallo de publicación simulado");
        when(ingesta.ingerirDocumento(documento)).thenThrow(causa);

        assertSame(causa, assertThrows(IllegalStateException.class,
                () -> new ServicioIncorporacionDocumentos(fuente, ingesta).incorporar("aviso")));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n"})
    void exigeUnIdentificadorAntesDeObtenerContenido(String identificador) {
        assertThrows(IllegalArgumentException.class,
                () -> new ServicioIncorporacionDocumentos(fuente, ingesta).incorporar(identificador));
        verifyNoInteractions(fuente, ingesta);
    }

    @Test
    void intercambiaFuentesYReemplazaSoloElDocumentoDelMismoOrigen() throws Exception {
        GeneradorVectores vectores = mock(GeneradorVectores.class);
        AlmacenDocumental almacen = mock(AlmacenDocumental.class);
        when(vectores.generarVectores(anyList())).thenReturn(List.of(new float[]{1, 0}));
        ServicioIngesta ingestaReal = new ServicioIngesta(vectores, almacen, new ParametrosIngesta(8, 600, 50), org.mockito.Mockito.mock(com.rag.aplicacion.puerto.CatalogoCve.class));
        Fuente primera = identificador -> Optional.of(new DocumentoFuente(
                identificador, "Primer documento", "https://primera.invalid/aviso"));
        Fuente segunda = identificador -> Optional.of(new DocumentoFuente(
                identificador, "Segundo documento", "https://segunda.invalid/aviso"));
        ServicioIncorporacionDocumentos desdePrimera = new ServicioIncorporacionDocumentos(primera, ingestaReal);
        ServicioIncorporacionDocumentos desdeSegunda = new ServicioIncorporacionDocumentos(segunda, ingestaReal);

        String idPrimera = desdePrimera.incorporar("aviso").orElseThrow();
        String idRepetido = desdePrimera.incorporar("aviso").orElseThrow();
        String idSegunda = desdeSegunda.incorporar("aviso").orElseThrow();

        assertEquals(idPrimera, idRepetido);
        assertNotEquals(idPrimera, idSegunda);
        verify(almacen, times(2)).eliminarPorIdDocumento(idPrimera);
        verify(almacen).eliminarPorIdDocumento(idSegunda);
        verify(almacen, times(3)).guardar(anyList());
    }
}
