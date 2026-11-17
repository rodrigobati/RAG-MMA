package com.rag.aplicacion;

import com.rag.aplicacion.modelo.AlcanceDocumental;
import com.rag.aplicacion.modelo.FragmentoRecuperado;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.ResultadoRecuperacion;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.error.ExcepcionServicioExterno;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class ServicioRecuperacionDocumental {
    private static final Logger LOG = LoggerFactory.getLogger(ServicioRecuperacionDocumental.class);

    private final GeneradorVectores generadorVectores;
    private final AlmacenDocumental almacen;
    private final ModoRecuperacion modo;
    private final TipoPuntuacion tipoVectorial;
    private final int limiteVectorial;
    private final int limiteLexico;
    private final int constanteRrf;

    public ServicioRecuperacionDocumental(
            GeneradorVectores generadorVectores,
            AlmacenDocumental almacen,
            ModoRecuperacion modo,
            TipoPuntuacion tipoVectorial,
            int limiteVectorial,
            int limiteLexico,
            int constanteRrf) {
        this.generadorVectores = generadorVectores;
        this.almacen = almacen;
        this.modo = modo;
        this.tipoVectorial = tipoVectorial;
        this.limiteVectorial = limiteVectorial;
        this.limiteLexico = limiteLexico;
        this.constanteRrf = constanteRrf;
    }

    public ResultadoRecuperacion recuperar(String pregunta, int k, AlcanceDocumental alcance)
            throws Exception {
        long inicio = System.nanoTime();
        long vectorizacionMs = 0;
        long vectorialMs = 0;
        long lexicoMs = 0;
        List<FragmentoRecuperado> vectoriales = List.of();
        List<FragmentoRecuperado> lexicos = List.of();
        List<FragmentoRecuperado> seleccionados = List.of();
        int duplicados = 0;
        String etapa = "alcance";

        try {
            if (alcance.tipo() != AlcanceDocumental.Tipo.SIN_COINCIDENCIAS) {
                if (modo != ModoRecuperacion.VECTORIAL) {
                    etapa = "BM25";
                    long inicioLexico = System.nanoTime();
                    lexicos = almacen.buscarLexico(
                            pregunta, modo == ModoRecuperacion.HIBRIDA ? limiteLexico : k, alcance.ids());
                    lexicoMs = transcurrido(inicioLexico);
                }
                if (modo != ModoRecuperacion.LEXICA) {
                    etapa = "vectorización";
                    long inicioVectores = System.nanoTime();
                    float[] vector = generadorVectores.generarVector(pregunta);
                    vectorizacionMs = transcurrido(inicioVectores);
                    etapa = "búsqueda vectorial";
                    long inicioBusqueda = System.nanoTime();
                    vectoriales = almacen.buscar(
                            vector, modo == ModoRecuperacion.HIBRIDA ? limiteVectorial : k, alcance.ids());
                    vectorialMs = transcurrido(inicioBusqueda);
                }

                etapa = "selección";
                if (modo == ModoRecuperacion.HIBRIDA) {
                    Map<String, FragmentoRecuperado> fusion = new HashMap<>();
                    int utiles = acumularRrf(vectoriales, fusion) + acumularRrf(lexicos, fusion);
                    duplicados = utiles - fusion.size();
                    seleccionados = fusion.values().stream()
                            .sorted(Comparator.comparingDouble(FragmentoRecuperado::puntuacion)
                                    .reversed().thenComparing(FragmentoRecuperado::idPunto))
                            .limit(k)
                            .toList();
                } else {
                    List<FragmentoRecuperado> candidatos =
                            modo == ModoRecuperacion.LEXICA ? lexicos : vectoriales;
                    seleccionados = candidatos.stream()
                            .filter(ServicioRecuperacionDocumental::tieneTexto)
                            .limit(k)
                            .toList();
                }
            }
        } catch (Exception excepcion) {
            LOG.warn("Recuperación fallida. modo={} alcance={} etapa={} totalMs={} error={}",
                    modo, alcance.tipo(), etapa, transcurrido(inicio), excepcion.getClass().getSimpleName());
            throw excepcion;
        }

        var tiempos = new ResultadoRecuperacion.Tiempos(
                vectorizacionMs, vectorialMs, lexicoMs, transcurrido(inicio));
        LOG.info("Recuperación modo={} alcance={} k={} vectoriales={} léxicos={} duplicados={} "
                        + "seleccionados={} tiempos={}",
                modo, alcance.tipo(), k, vectoriales.size(), lexicos.size(), duplicados,
                seleccionados.size(), tiempos);
        LOG.debug("Límites vectorial={} léxico={} constanteRrf={}", limiteVectorial, limiteLexico, constanteRrf);
        TipoPuntuacion tipoPuntuacion = switch (modo) {
            case VECTORIAL -> tipoVectorial;
            case LEXICA -> TipoPuntuacion.BM25;
            case HIBRIDA -> TipoPuntuacion.RRF;
        };
        return new ResultadoRecuperacion(
                modo, tipoPuntuacion, alcance, vectoriales, lexicos, seleccionados, duplicados, tiempos);
    }

    private int acumularRrf(List<FragmentoRecuperado> candidatos, Map<String, FragmentoRecuperado> fusion) {
        Set<String> puntosDeLaRama = new HashSet<>();
        int conTexto = 0;
        for (int i = 0; i < candidatos.size(); i++) {
            FragmentoRecuperado candidato = candidatos.get(i);
            if (!tieneTexto(candidato)) {
                continue;
            }
            conTexto++;
            if (!puntosDeLaRama.add(candidato.idPunto())) {
                continue;
            }
            double contribucion = 1.0 / (constanteRrf + i + 1.0);
            fusion.merge(candidato.idPunto(), candidato.conPuntuacion(contribucion), (anterior, nuevo) -> {
                if (!anterior.conPuntuacion(0).equals(nuevo.conPuntuacion(0))) {
                    throw new ExcepcionServicioExterno("Qdrant",
                            "El contenido de un punto cambió entre las dos búsquedas documentales");
                }
                return anterior.conPuntuacion(anterior.puntuacion() + nuevo.puntuacion());
            });
        }
        return conTexto;
    }

    private static boolean tieneTexto(FragmentoRecuperado fragmento) {
        return fragmento.texto() != null && !fragmento.texto().isBlank();
    }

    private static long transcurrido(long inicio) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
    }
}
