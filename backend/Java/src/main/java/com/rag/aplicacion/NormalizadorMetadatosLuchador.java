package com.rag.aplicacion;

import com.rag.aplicacion.fabrica.FabricaCategoriaPeso;
import com.rag.aplicacion.fabrica.FabricaEstilosPelea;
import com.rag.aplicacion.fabrica.FabricaGuardia;
import com.rag.dominio.CategoriaPeso;
import com.rag.dominio.EstiloPelea;
import com.rag.dominio.Guardia;
import com.rag.dominio.Luchador;
import com.rag.dominio.RecordCombates;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class NormalizadorMetadatosLuchador {

    private static final int LONGITUD_MAXIMA_NOTAS = 2000;

    private static final List<DefinicionPais> PAISES = List.of(
            new DefinicionPais("Georgia", List.of("georgia", "georgiano", "georgiana", "georgian")),
            new DefinicionPais("Russia", List.of("rusia", "russia", "ruso", "rusa", "russian")),
            new DefinicionPais("United States",
                    List.of("estados unidos", "united states", "estadounidense", "american", "americano")),
            new DefinicionPais("Brazil", List.of("brasil", "brazil", "brasileno", "brasilena", "brazilian")),
            new DefinicionPais("Mexico", List.of("mexico", "mexicano", "mexicana", "mexican")),
            new DefinicionPais("Ireland", List.of("irlanda", "irlandes", "irlandesa", "irish", "ireland")),
            new DefinicionPais("Spain", List.of("espana", "espanol", "espanola", "spanish", "spain")),
            new DefinicionPais("Armenia", List.of("armenia", "armenio", "armenian")),
            new DefinicionPais("Australia",
                    List.of("australia", "australiano", "australiana", "australian")));

    private final FabricaCategoriaPeso fabricaCategoriaPeso;
    private final FabricaEstilosPelea fabricaEstilosPelea;
    private final FabricaGuardia fabricaGuardia;

    public NormalizadorMetadatosLuchador(
            FabricaCategoriaPeso fabricaCategoriaPeso,
            FabricaEstilosPelea fabricaEstilosPelea,
            FabricaGuardia fabricaGuardia) {
        this.fabricaCategoriaPeso = fabricaCategoriaPeso;
        this.fabricaEstilosPelea = fabricaEstilosPelea;
        this.fabricaGuardia = fabricaGuardia;
    }

    public Luchador normalizar(Luchador luchador, String textoFuente) {
        if (luchador == null) {
            return null;
        }

        String fuente = normalizarTexto(textoFuente);

        luchador.setIdDocumento(limpiarTexto(luchador.idDocumento()));
        luchador.setNombre(limpiarTexto(luchador.nombre()));
        luchador.setApodo(normalizarApodo(luchador.apodo(), fuente));
        luchador.setNacionalidad(normalizarNacionalidad(luchador.nacionalidad(), fuente));
        luchador.actualizarCategoriaPeso(normalizarCategoriaPeso(
                luchador.nombreCategoriaPeso(),
                fuente));
        luchador.actualizarGuardia(normalizarGuardia(
                luchador.nombreGuardia(),
                fuente));
        luchador.actualizarEstilosPelea(normalizarEstilosPelea(
                luchador.descripcionEstilosPelea(),
                fuente));
        luchador.setFechaNacimiento(normalizarFechaNacimiento(luchador.fechaNacimiento(), fuente));
        luchador.setDebutUfc(normalizarDebutUfc(luchador.debutUfc(), luchador.fechaNacimiento(), fuente));

        luchador.setAltura(normalizarNumeroEtiquetado(
                "altura", luchador.altura(), fuente, List.of("altura", "altura"), 120, 230));
        luchador.setAlcance(normalizarNumeroEtiquetado(
                "reach", luchador.alcance(), fuente, List.of("alcance", "reach", "envergadura"), 120, 260));
        luchador.setVictoriasTotales(normalizarNumeroEtiquetado(
                "victoriasTotales", luchador.victoriasTotales(), fuente,
                List.of("victorias", "wins", "record", "registro"), 0, 200));
        luchador.setDerrotasTotales(normalizarNumeroEtiquetado(
                "totalLosses", luchador.derrotasTotales(), fuente,
                List.of("derrotas", "losses", "record", "registro"), 0, 200));
        luchador.setEmpatesTotales(normalizarNumeroEtiquetado(
                "totalDraws", luchador.empatesTotales(), fuente,
                List.of("empates", "draws", "record", "registro"), 0, 100));
        luchador.setVictoriasKo(normalizarNumeroEtiquetado(
                "koWins", luchador.victoriasKo(), fuente, List.of("ko", "tko", "nocaut"), 0, 200));
        luchador.setVictoriasSumision(normalizarNumeroEtiquetado(
                "submissionWins", luchador.victoriasSumision(), fuente,
                List.of("sumisiones", "submissions", "submission"), 0, 200));
        luchador.setVictoriasDecision(normalizarNumeroEtiquetado(
                "decisionWins", luchador.victoriasDecision(), fuente,
                List.of("decisiones", "decisions", "decision"), 0, 200));
        luchador.setPosicionRanking(normalizarNumeroEtiquetado(
                "rankPosition", luchador.posicionRanking(), fuente,
                List.of("ranking", "rank", "puesto", "posicion"), 1, 100));

        normalizarConsistenciaRegistro(luchador);
        luchador.setPoseeTitulo(normalizarPosesionTitulo(luchador.poseeTitulo(), fuente));
        luchador.setNotas(normalizarNotas(luchador.notas()));
        return luchador;
    }

    private String normalizarApodo(String apodoCrudo, String fuente) {
        String apodo = limpiarTexto(apodoCrudo);
        if (apodo == null) {
            return null;
        }
        apodo = apodo.replaceAll("^[\\\"']+|[\\\"']+$", "").trim();
        if (apodo.isBlank() || !contieneTermino(fuente, normalizarTexto(apodo))) {
            descartar("apodo", apodoCrudo, "no aparece en el texto fuente");
            return null;
        }
        return apodo;
    }

    private String normalizarNacionalidad(String nacionalidadCruda, String fuente) {
        List<DefinicionPais> paisesExplicitos = PAISES.stream()
                .filter(pais -> tieneNacionalidadExplicita(fuente, pais))
                .toList();
        if (!paisesExplicitos.isEmpty()) {
            return unirPaises(paisesExplicitos);
        }

        DefinicionPais paisNacimiento = inferirPaisNacimiento(fuente);
        if (paisNacimiento != null) {
            return paisNacimiento.canonico();
        }

        List<DefinicionPais> paisesExtraidos = paisesMencionados(normalizarTexto(nacionalidadCruda)).stream()
                .filter(pais -> pais.alias().stream().anyMatch(alias -> contieneTermino(fuente, alias)))
                .toList();
        if (!paisesExtraidos.isEmpty()) {
            return unirPaises(paisesExtraidos);
        }

        if (nacionalidadCruda != null) {
            descartar("nacionalidad", nacionalidadCruda, "no tiene evidencia suficiente en el texto fuente");
        }
        return null;
    }

    private boolean tieneNacionalidadExplicita(String fuente, DefinicionPais pais) {
        String patronPais = alternativas(pais.alias());
        return Pattern.compile("(?:nacionalidad|ciudadania|ciudadano|ciudadana)[^\\n.]{0,50}(?:"
                + patronPais + ")").matcher(fuente).find()
                || Pattern.compile("(?:peleador|luchador|luchador)\\s+(?:de nacionalidad\\s+)?(?:"
                        + patronPais + ")").matcher(fuente).find()
                || Pattern.compile("\\bes\\s+(?:" + patronPais + ")\\b").matcher(fuente).find();
    }

    private DefinicionPais inferirPaisNacimiento(String fuente) {
        Matcher coincidenciasNacimiento = Pattern.compile("(?:nacid[oa]?|nacio)[^\\n.]{0,80}").matcher(fuente);
        while (coincidenciasNacimiento.find()) {
            String contextoNacimiento = coincidenciasNacimiento.group();
            DefinicionPais primerPais = null;
            int primeraPosicion = Integer.MAX_VALUE;

            for (DefinicionPais pais : PAISES) {
                for (String alias : pais.alias()) {
                    Matcher coincidenciaAlias = patronTermino(alias).matcher(contextoNacimiento);
                    if (coincidenciaAlias.find() && coincidenciaAlias.start() < primeraPosicion) {
                        primerPais = pais;
                        primeraPosicion = coincidenciaAlias.start();
                    }
                }
            }

            if (primerPais != null) {
                return primerPais;
            }
        }
        return null;
    }

    private List<DefinicionPais> paisesMencionados(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }
        return PAISES.stream()
                .filter(pais -> pais.alias().stream().anyMatch(alias -> contieneTermino(texto, alias)))
                .toList();
    }

    private String unirPaises(List<DefinicionPais> paises) {
        return paises.stream()
                .map(DefinicionPais::canonico)
                .distinct()
                .reduce((left, right) -> left + "/" + right)
                .orElse(null);
    }

    private CategoriaPeso normalizarCategoriaPeso(
            String categoriaPesoCruda,
            String fuente) {
        CategoriaPeso categoriaCruda = fabricaCategoriaPeso
                .crearDesde(categoriaPesoCruda)
                .orElse(null);
        if (categoriaCruda != null
                && fabricaCategoriaPeso.apareceEn(
                        categoriaCruda,
                        fuente)) {
            return categoriaCruda;
        }

        CategoriaPeso categoriaFuente = fabricaCategoriaPeso
                .crearDesde(fuente)
                .orElse(null);
        if (categoriaFuente != null) {
            return categoriaFuente;
        }

        if (categoriaPesoCruda != null) {
            descartar("categoriaPeso", categoriaPesoCruda, "no aparece en el texto fuente");
        }
        return null;
    }

    private Guardia normalizarGuardia(
            String guardiaCruda,
            String fuente) {
        Guardia guardia = fabricaGuardia
                .crearDesde(guardiaCruda)
                .orElse(null);
        if (guardia == null) {
            return null;
        }
        if (!fabricaGuardia.apareceEn(guardia, fuente)) {
            descartar("guardia", guardiaCruda, "la guardia no está declarada en el texto fuente");
            return null;
        }
        return guardia;
    }

    private Set<EstiloPelea> normalizarEstilosPelea(
            String estiloCrudo,
            String fuente) {
        String estiloCrudoNormalizado = normalizarTexto(estiloCrudo);
        if (estiloCrudoNormalizado.isBlank()) {
            return Set.of();
        }

        Set<EstiloPelea> estilos = fabricaEstilosPelea
                .crearRespaldadosPor(estiloCrudoNormalizado, fuente);
        if (estilos.isEmpty()) {
            descartar("estiloPelea", estiloCrudo, "los estilos extraídos no están respaldados por el texto");
            return Set.of();
        }
        return estilos;
    }

    private LocalDate normalizarFechaNacimiento(LocalDate fechaNacimiento, String fuente) {
        if (fechaNacimiento == null) {
            return null;
        }

        LocalDate today = LocalDate.now();
        if (fechaNacimiento.isAfter(today.minusYears(16)) || fechaNacimiento.isBefore(today.minusYears(90))) {
            descartar("fechaNacimiento", fechaNacimiento, "fecha fuera del rango plausible");
            return null;
        }
        if (!fechaTieneEvidencia(fechaNacimiento, fuente, List.of("fecha de nacimiento", "nacio", "nacido", "nacida"))) {
            descartar("fechaNacimiento", fechaNacimiento, "fecha sin evidencia en el texto fuente");
            return null;
        }
        return fechaNacimiento;
    }

    private LocalDate normalizarDebutUfc(LocalDate debutUfc, LocalDate fechaNacimiento, String fuente) {
        if (debutUfc == null) {
            return null;
        }
        if (debutUfc.isAfter(LocalDate.now())
                || (fechaNacimiento != null && debutUfc.isBefore(fechaNacimiento.plusYears(16)))) {
            descartar("debutUfc", debutUfc, "fecha fuera del rango plausible");
            return null;
        }
        if (!fechaTieneEvidencia(debutUfc, fuente, List.of("debut", "ufc"))) {
            descartar("debutUfc", debutUfc, "fecha sin evidencia en el texto fuente");
            return null;
        }
        return debutUfc;
    }

    private boolean fechaTieneEvidencia(LocalDate fecha, String fuente, List<String> etiquetas) {
        return fuente.contains(fecha.toString()) || fuenteTieneNumeroEtiquetado(fuente, etiquetas, fecha.getYear());
    }

    private Integer normalizarNumeroEtiquetado(
            String campo,
            Integer valor,
            String fuente,
            List<String> etiquetas,
            int minimum,
            int maximum) {
        if (valor == null) {
            return null;
        }
        if (valor < minimum || valor > maximum) {
            descartar(campo, valor, "valor fuera del rango permitido " + minimum + "-" + maximum);
            return null;
        }
        if (!fuenteTieneNumeroEtiquetado(fuente, etiquetas, valor)) {
            descartar(campo, valor, "el número no aparece asociado al campo en el texto fuente");
            return null;
        }
        return valor;
    }

    private boolean fuenteTieneNumeroEtiquetado(String fuente, List<String> etiquetas, int valor) {
        String patronEtiquetas = alternativas(etiquetas);
        String patronNumero = "(?<!\\d)" + valor + "(?!\\d)";
        Pattern etiquetaAntesNumero = Pattern.compile(
                "(?:" + patronEtiquetas + ")[^\\n.]{0,60}" + patronNumero);
        Pattern numeroAntesEtiqueta = Pattern.compile(
                patronNumero + "[^\\n.]{0,40}(?:" + patronEtiquetas + ")");
        return etiquetaAntesNumero.matcher(fuente).find() || numeroAntesEtiqueta.matcher(fuente).find();
    }

    private void normalizarConsistenciaRegistro(Luchador luchador) {
        boolean desgloseInconsistente = luchador.victoriasTotales() != null
                && valorOZero(luchador.victoriasKo())
                        + valorOZero(luchador.victoriasSumision())
                        + valorOZero(luchador.victoriasDecision())
                        > luchador.victoriasTotales();

        RecordCombates record = RecordCombates.normalizado(
                luchador.victoriasTotales(),
                luchador.derrotasTotales(),
                luchador.empatesTotales(),
                luchador.victoriasKo(),
                luchador.victoriasSumision(),
                luchador.victoriasDecision());
        luchador.actualizarRecord(record);

        if (desgloseInconsistente) {
            System.err.println("Advertencia: desglose de victorias inconsistente; se descartan sus componentes");
        }
    }

    private int valorOZero(Integer valor) {
        return valor == null ? 0 : valor;
    }

    private Boolean normalizarPosesionTitulo(Boolean poseeTitulo, String fuente) {
        if (poseeTitulo == null) {
            return null;
        }

        boolean campeonActualExplicito = Pattern.compile(
                "(?:campeon actual|campeona actual|actual campeon|actual campeona|title holder|posee el titulo)")
                .matcher(fuente).find();
        boolean noCampeonExplicito = Pattern.compile(
                "(?:no es campeon|no es campeona|sin titulo|excampeon|excampeona|former champion)")
                .matcher(fuente).find();

        if (poseeTitulo && campeonActualExplicito) {
            return true;
        }
        if (!poseeTitulo && noCampeonExplicito) {
            return false;
        }

        descartar("poseeTitulo", poseeTitulo, "el estado del título no está declarado explícitamente");
        return null;
    }

    private String normalizarNotas(String notas) {
        String notasNormalizadas = limpiarTexto(notas);
        if (notasNormalizadas == null) {
            return null;
        }
        return notasNormalizadas.length() <= LONGITUD_MAXIMA_NOTAS
                ? notasNormalizadas
                : notasNormalizadas.substring(0, LONGITUD_MAXIMA_NOTAS);
    }

    private String limpiarTexto(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.replaceAll("\\s+", " ").trim();
        return limpio.isBlank() || limpio.equalsIgnoreCase("null")
                || limpio.equalsIgnoreCase("unknown") || limpio.equalsIgnoreCase("n/a")
                        ? null
                        : limpio;
    }

    private String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace('–', '-')
                .trim();
    }

    private boolean contieneTermino(String texto, String termino) {
        return texto != null && termino != null && !termino.isBlank()
                && patronTermino(termino).matcher(texto).find();
    }

    private Pattern patronTermino(String termino) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])"
                + Pattern.quote(termino)
                + "(?![\\p{L}\\p{N}])");
    }

    private String alternativas(List<String> terminos) {
        return terminos.stream()
                .map(Pattern::quote)
                .reduce((left, right) -> left + "|" + right)
                .orElse("(?!)");
    }

    private void descartar(String campo, Object valor, String razon) {
        System.err.println("Advertencia: metadatos descartados [" + campo + "=" + valor + "]: " + razon);
    }

    private record DefinicionPais(String canonico, List<String> alias) {
    }

}
