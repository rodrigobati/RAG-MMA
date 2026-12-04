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
import java.util.regex.Pattern;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

public class ServicioRecuperacionDocumental {
    private static final Logger LOG = LoggerFactory.getLogger(ServicioRecuperacionDocumental.class);

    private final GeneradorVectores generadorVectores;
    private final AlmacenDocumental almacen;
    private final ModoRecuperacion modo;
    private final TipoPuntuacion tipoVectorial;
    private final int limiteVectorial;
    private final int limiteLexico;
    private final int constanteRrf;
    private Pattern identificadorCve = Pattern.compile("\\bCVE-[0-9]{4}-[0-9]{4,}\\b", Pattern.CASE_INSENSITIVE);
    private Predicate<FragmentoRecuperado> esDescripcion;
    private Pattern consultaDescriptiva = Pattern.compile(
            "\\b(?:que\\s+vulnerabilidad(?:es)?\\s+describ\\w*"
                    + "|(?:describ\\w*|explic\\w*)\\s+(?:(?:la|las|una|unas|esta|estas)\\s+)?(?:vulnerabilidad(?:es)?|cve)"
                    + "|en\\s+que\\s+consiste(?:n)?\\s+(?:(?:la|las|una|unas|esta|estas)\\s+)?(?:vulnerabilidad(?:es)?|cve))\\b");

    public ServicioRecuperacionDocumental(
            GeneradorVectores generadorVectores,
            AlmacenDocumental almacen,
            ModoRecuperacion modo,
            TipoPuntuacion tipoVectorial,
            int limiteVectorial,
            int limiteLexico,
            int constanteRrf) {
        this(generadorVectores, almacen, modo, tipoVectorial, limiteVectorial, limiteLexico, constanteRrf, null);
    }

    public ServicioRecuperacionDocumental(
            GeneradorVectores generadorVectores, AlmacenDocumental almacen, ModoRecuperacion modo,
            TipoPuntuacion tipoVectorial, int limiteVectorial, int limiteLexico, int constanteRrf,
            Predicate<FragmentoRecuperado> esDescripcion) {
        this.generadorVectores = generadorVectores;
        this.almacen = almacen;
        this.modo = modo;
        this.tipoVectorial = tipoVectorial;
        this.limiteVectorial = limiteVectorial;
        this.limiteLexico = limiteLexico;
        this.constanteRrf = constanteRrf;
        this.esDescripcion = esDescripcion;
    }

    public ResultadoRecuperacion recuperar(String pregunta, int k, AlcanceDocumental alcance)
            throws Exception {
        return recuperar(pregunta, k, alcance, null);
    }

    public ResultadoRecuperacion recuperar(String pregunta, int k, AlcanceDocumental alcance,
            ModoRecuperacion modoSolicitado) throws Exception {
        ModoRecuperacion modo = modoSolicitado == null ? this.modo : modoSolicitado;
        boolean priorizar = esDescripcion != null && alcance.tipo() == AlcanceDocumental.Tipo.SOLO_DOCUMENTOS
                && consultaDescriptiva.matcher(Normalizer.normalize(pregunta, Normalizer.Form.NFD)
                        .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)).find();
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
                            consultaLexica(pregunta, alcance),
                            priorizar ? Math.max(k, limiteLexico)
                                    : modo == ModoRecuperacion.HIBRIDA ? limiteLexico : k, alcance.ids());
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
                            vector, priorizar ? Math.max(k, limiteVectorial)
                                    : modo == ModoRecuperacion.HIBRIDA ? limiteVectorial : k, alcance.ids());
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
                            .toList();
                } else {
                    List<FragmentoRecuperado> candidatos =
                            modo == ModoRecuperacion.LEXICA ? lexicos : vectoriales;
                    seleccionados = candidatos.stream()
                            .filter(ServicioRecuperacionDocumental::tieneTexto)
                            .toList();
                }
                var pasajes = seleccionados.stream();
                if (priorizar) {
                    // Orden estable: conserva el ranking relativo y las puntuaciones de cada grupo.
                    pasajes = pasajes.sorted(Comparator.comparing(fragmento -> !esDescripcion.test(fragmento)));
                }
                seleccionados = pasajes.limit(k).toList();
            }
        } catch (Exception excepcion) {
            LOG.warn("Recuperación fallida. modo={} alcance={} etapa={} totalMs={} error={}",
                    modo, alcance.tipo(), etapa, transcurrido(inicio), excepcion.getClass().getSimpleName());
            throw excepcion;
        }

        var tiempos = new ResultadoRecuperacion.Tiempos(
                vectorizacionMs, vectorialMs, lexicoMs, transcurrido(inicio));
        LOG.info("Recuperación modo={} alcance={} k={} vectoriales={} léxicos={} duplicados={} "
                        + "seleccionados={} prioridadDescripciones={} tiempos={}",
                modo, alcance.tipo(), k, vectoriales.size(), lexicos.size(), duplicados,
                seleccionados.size(), priorizar, tiempos);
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

    private String consultaLexica(String pregunta, AlcanceDocumental alcance) {
        if (alcance.tipo() != AlcanceDocumental.Tipo.SOLO_DOCUMENTOS) {
            return pregunta;
        }
        String texto = identificadorCve.matcher(pregunta).replaceAll(" ").replaceAll("\\s+", " ").trim();
        // Un ID sin otra información sigue siendo una consulta léxica válida.
        return texto.codePoints().anyMatch(Character::isLetterOrDigit) ? texto : pregunta;
    }

    private static boolean tieneTexto(FragmentoRecuperado fragmento) {
        return fragmento.texto() != null && !fragmento.texto().isBlank();
    }

    private static long transcurrido(long inicio) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
    }
}
