package com.rag.aplicacion;

import com.rag.aplicacion.fabrica.FabricaCategoriaPeso;
import com.rag.aplicacion.fabrica.FabricaEstilosPelea;
import com.rag.dominio.CategoriaPeso;
import com.rag.dominio.EstiloPelea;
import com.rag.dominio.Luchador;
import com.rag.aplicacion.modelo.ResultadoConsultaEstructurada;
import com.rag.repositorio.RepositorioLuchadores;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ServicioConsultasEstructuradas {

    private final RepositorioLuchadores repositorioLuchadores;
    private final FabricaCategoriaPeso fabricaCategoriaPeso;
    private final FabricaEstilosPelea fabricaEstilosPelea;
    private static final List<FiltroConsulta> FILTROS_NACIONALIDAD = List.of(
            new FiltroConsulta("Georgia",
                    List.of("georgia", "georgiano", "georgiana", "georgianos", "georgianas"),
                    List.of("georgia")),
            new FiltroConsulta("Rusia",
                    List.of("rusia", "ruso", "rusa", "rusos", "rusas", "russia"),
                    List.of("rusia", "russia")),
            new FiltroConsulta("Estados Unidos",
                    List.of("estados unidos", "estadounidense", "estadounidenses", "americano", "americana", "usa"),
                    List.of("estados unidos", "united states", "usa")),
            new FiltroConsulta("Brasil",
                    List.of("brasil", "brasileno", "brasilena", "brasilenos", "brasilenas", "brazil"),
                    List.of("brasil", "brazil")),
            new FiltroConsulta("Mexico",
                    List.of("mexico", "mexicano", "mexicana", "mexicanos", "mexicanas"),
                    List.of("mexico", "méxico")),
            new FiltroConsulta("Irlanda",
                    List.of("irlanda", "irlandes", "irlandesa", "irlandeses", "irlandesas", "ireland"),
                    List.of("irlanda", "ireland")),
            new FiltroConsulta("España",
                    List.of("espana", "espanol", "espanola", "espanoles", "espanolas", "spain"),
                    List.of("españa", "spain")));

    public String ejecutarConsultaEstructurada(String pregunta) {
        return ejecutarConsultaEstructuradaConCoincidencias(pregunta).respuesta();
    }

    public ResultadoConsultaEstructurada ejecutarConsultaEstructuradaConCoincidencias(String pregunta) {
        System.out.println("\n======================================");
        System.out.println("=== EJECUTANDO CONSULTA ESTRUCTURADA ===");
        System.out.println("======================================");
        System.out.println("Pregunta: " + pregunta);
        ResultadoConsultaEstructurada resultadoMejorado = intentarEjecutarConsultaMejorada(pregunta);
        if (resultadoMejorado != null) {
            return resultadoMejorado;
        }

        System.out.println("⚠️ No se pudo interpretar la consulta estructurada");
        System.out.println("======================================\n");
        return new ResultadoConsultaEstructurada(
                "No se pudo interpretar la consulta estructurada. Por favor reformula la pregunta.",
                List.of(),
                false);
    }

    private String formatearResultados(List<Luchador> luchadores, String descripcionConsulta) {
        if (luchadores.isEmpty()) {
            if (descripcionConsulta.toLowerCase(Locale.ROOT).contains("conteo")) {
                return "📊 " + descripcionConsulta + ": 0 peleador(es)";
            }
            return "No se encontraron peleadores que cumplan con el criterio: " + descripcionConsulta;
        }

        StringBuilder constructorRespuesta = new StringBuilder();

        // Si es una consulta de conteo, destacar el número primero
        if (descripcionConsulta.toLowerCase().contains("conteo")) {
            constructorRespuesta.append("📊 ").append(descripcionConsulta).append(": ").append(luchadores.size()).append(" peleador(es)\n\n");
        }
        // Si es un listado completo, mostrar encabezado simple
        else if (descripcionConsulta.toLowerCase().contains("listado")) {
            constructorRespuesta.append("📋 ").append(descripcionConsulta).append(" (").append(luchadores.size())
                    .append(" peleador(es)):\n\n");
        } else {
            constructorRespuesta.append("Resultados para: ").append(descripcionConsulta).append("\n\n");
            constructorRespuesta.append("Se encontraron ").append(luchadores.size()).append(" peleador(es):\n\n");
        }

        for (Luchador luchador : luchadores) {
            constructorRespuesta.append("• ").append(luchador.nombre());
            if (luchador.apodo() != null) {
                constructorRespuesta.append(" \"").append(luchador.apodo()).append("\"");
            }
            constructorRespuesta.append("\n");

            if (luchador.nacionalidad() != null) {
                constructorRespuesta.append("  - Nacionalidad: ").append(luchador.nacionalidad()).append("\n");
            }
            if (luchador.fechaNacimiento() != null) {
                constructorRespuesta.append("  - Fecha de nacimiento: ").append(luchador.fechaNacimiento()).append("\n");
            }
            if (luchador.categoriaPeso() != null) {
                constructorRespuesta.append("  - Categoría: ").append(luchador.nombreCategoriaPeso()).append("\n");
            }
            if (luchador.victoriasTotales() != null || luchador.derrotasTotales() != null) {
                constructorRespuesta.append("  - Récord: ").append(luchador.victoriasTotales()).append("-")
                        .append(luchador.derrotasTotales());
                if (luchador.empatesTotales() != null && luchador.empatesTotales() > 0) {
                    constructorRespuesta.append("-").append(luchador.empatesTotales());
                }
                constructorRespuesta.append("\n");
            }
            if (!luchador.estilosPelea().isEmpty()) {
                constructorRespuesta.append("  - Estilo: ").append(luchador.descripcionEstilosPelea()).append("\n");
            }
            if (Boolean.TRUE.equals(luchador.poseeTitulo())) {
                constructorRespuesta.append("  - 🏆 Campeón actual\n");
            }
            constructorRespuesta.append("\n");
        }

        return constructorRespuesta.toString();
    }

    private ResultadoConsultaEstructurada intentarEjecutarConsultaMejorada(String pregunta) {
        String preguntaNormalizada = normalizar(pregunta);

        Optional<Luchador> luchadorMencionado = buscarLuchadorMencionado(preguntaNormalizada);
        if (luchadorMencionado.isPresent() && preguntaPorCampoIndividual(preguntaNormalizada)) {
            Luchador luchador = luchadorMencionado.get();
            String descripcion = "Datos estructurados de " + luchador.nombre();
            return construirResultadoPersonalizado(
                    formatearRespuestaIndividual(luchador, preguntaNormalizada),
                    List.of(luchador),
                    descripcion);
        }

        boolean conteoSolicitado = solicitaConteo(preguntaNormalizada);
        List<Luchador> resultados = null;
        List<String> criterios = new ArrayList<>();
        boolean interpretada = false;

        if (contieneAlguno(preguntaNormalizada, List.of("nacieron", "nacido", "nacida", "fecha de nacimiento"))) {
            Integer anio = extraerAnio(pregunta);
            if (anio != null) {
                if (contieneAlguno(preguntaNormalizada, List.of("despues de", "posterior a"))) {
                    resultados = intersectarResultados(resultados,
                            repositorioLuchadores.buscarNacidosDespuesDe(LocalDate.of(anio, 1, 1)));
                    criterios.add("nacidos despues de " + anio);
                    interpretada = true;
                } else if (contieneAlguno(preguntaNormalizada, List.of("antes de", "anterior a"))) {
                    resultados = intersectarResultados(resultados,
                            repositorioLuchadores.buscarNacidosAntesDe(LocalDate.of(anio, 12, 31)));
                    criterios.add("nacidos antes de " + anio);
                    interpretada = true;
                } else {
                    resultados = intersectarResultados(resultados,
                            repositorioLuchadores.buscarNacidosEntre(
                                    LocalDate.of(anio, 1, 1),
                                    LocalDate.of(anio, 12, 31)));
                    criterios.add("nacidos en " + anio);
                    interpretada = true;
                }
            }
        }

        ComparacionNumerica comparacion = extraerComparacionNumerica(preguntaNormalizada);
        if (comparacion != null && contieneAlguno(preguntaNormalizada, List.of("victoria", "victorias", "ganado", "ganadas"))) {
            resultados = intersectarResultados(resultados, buscarPorVictorias(comparacion));
            criterios.add("victorias " + comparacion.descripcion());
            interpretada = true;
        }

        if (comparacion != null && contieneAlguno(preguntaNormalizada, List.of("derrota", "derrotas", "perdidas"))) {
            resultados = intersectarResultados(resultados, buscarPorDerrotas(comparacion));
            criterios.add("derrotas " + comparacion.descripcion());
            interpretada = true;
        }

        if (contieneAlguno(preguntaNormalizada, List.of("campeon", "campeones", "titulo", "cinturon"))) {
            boolean sinTitulo = contieneAlguno(preguntaNormalizada,
                    List.of("no campeon", "no son campeones", "sin titulo", "sin cinturon"));
            resultados = intersectarResultados(resultados,
                    sinTitulo ? repositorioLuchadores.buscarSinTitulo()
                            : repositorioLuchadores.buscarConTitulo());
            criterios.add(sinTitulo ? "sin titulo actual" : "campeones actuales");
            interpretada = true;
        }

        if (contieneAlguno(preguntaNormalizada, List.of("ranking", "rankeado", "rankeados", "top"))) {
            Integer posicion = extraerNumero(pregunta);
            if (posicion != null) {
                resultados = intersectarResultados(resultados,
                        repositorioLuchadores.buscarPorPosicionRankingHasta(posicion));
                criterios.add("ranking top " + posicion);
                interpretada = true;
            }
        }

        List<FiltroConsulta> nacionalidades = extraerFiltros(preguntaNormalizada, FILTROS_NACIONALIDAD);
        if (!nacionalidades.isEmpty()) {
            resultados = intersectarResultados(resultados, buscarPorFiltrosNacionalidad(nacionalidades));
            criterios.add("nacionalidad: " + unirEtiquetas(nacionalidades));
            interpretada = true;
        }

        Set<CategoriaPeso> categoriasPeso = fabricaCategoriaPeso
                .crearTodasDesde(preguntaNormalizada);
        if (!categoriasPeso.isEmpty()) {
            resultados = intersectarResultados(
                    resultados,
                    buscarPorCategoriasPeso(categoriasPeso));
            criterios.add("categoria: " + unirCategoriasPeso(categoriasPeso));
            interpretada = true;
        }

        Set<EstiloPelea> estilos = fabricaEstilosPelea
                .crearDesde(preguntaNormalizada);
        if (!estilos.isEmpty()) {
            resultados = intersectarResultados(
                    resultados,
                    buscarPorEstilosPelea(estilos));
            criterios.add("estilo: " + unirEstilosPelea(estilos));
            interpretada = true;
        }

        if (!interpretada && (conteoSolicitado || esConsultaListadoCompleto(preguntaNormalizada))) {
            resultados = repositorioLuchadores.buscarTodos();
            criterios.add("todos los peleadores");
            interpretada = true;
        }

        if (!interpretada) {
            return null;
        }

        String descripcionCriterios = String.join("; ", criterios);
        String descripcionConsulta = conteoSolicitado
                ? "Conteo de peleadores - " + descripcionCriterios
                : descripcionCriterios.equals("todos los peleadores")
                        ? "Listado completo de peleadores"
                        : "Filtros estructurados - " + descripcionCriterios;

        return construirResultado(resultados, descripcionConsulta);
    }

    private ResultadoConsultaEstructurada construirResultado(List<Luchador> luchadores, String descripcionConsulta) {
        registrarResultadoEstructurado(descripcionConsulta, luchadores.size());
        return new ResultadoConsultaEstructurada(
                formatearResultados(luchadores, descripcionConsulta),
                extraerIdsDocumentos(luchadores),
                true);
    }

    private ResultadoConsultaEstructurada construirResultadoPersonalizado(
            String respuesta,
            List<Luchador> luchadores,
            String descripcionConsulta) {
        registrarResultadoEstructurado(descripcionConsulta, luchadores.size());
        return new ResultadoConsultaEstructurada(respuesta, extraerIdsDocumentos(luchadores), true);
    }

    private void registrarResultadoEstructurado(String descripcionConsulta, int cantidadResultados) {
        System.out.println("Consulta ejecutada: " + descripcionConsulta);
        System.out.println("Resultados encontrados: " + cantidadResultados);
        System.out.println("======================================\n");
    }

    private List<String> extraerIdsDocumentos(List<Luchador> luchadores) {
        return luchadores.stream()
                .map(Luchador::idDocumento)
                .filter(Objects::nonNull)
                .filter(idDocumento -> !idDocumento.isBlank())
                .distinct()
                .toList();
    }

    private Optional<Luchador> buscarLuchadorMencionado(String preguntaNormalizada) {
        return repositorioLuchadores.buscarTodos().stream()
                .filter(luchador -> mencionaLuchador(preguntaNormalizada, luchador))
                .max(Comparator.comparingInt(luchador -> normalizar(luchador.nombre()).length()));
    }

    private boolean mencionaLuchador(String preguntaNormalizada, Luchador luchador) {
        String nombreNormalizado = normalizar(luchador.nombre());
        if (nombreNormalizado.isBlank()) {
            return false;
        }
        if (preguntaNormalizada.contains(nombreNormalizado)) {
            return true;
        }

        return Arrays.stream(nombreNormalizado.split("\\s+"))
                .filter(token -> token.length() >= 4)
                .anyMatch(token -> Pattern.compile("\\b" + Pattern.quote(token) + "\\b")
                        .matcher(preguntaNormalizada)
                        .find());
    }

    private boolean preguntaPorCampoIndividual(String preguntaNormalizada) {
        return contieneAlguno(preguntaNormalizada, List.of(
                "victoria", "derrota", "empate", "record", "ranking",
                "altura", "alcance", "fecha de nacimiento", "nacio",
                "nacionalidad", "categoria", "peso", "postura", "guardia",
                "campeon", "titulo", "estilo"));
    }

    private String formatearRespuestaIndividual(Luchador luchador, String preguntaNormalizada) {
        String nombre = luchador.nombre();

        if (preguntaNormalizada.contains("record")) {
            if (luchador.victoriasTotales() == null || luchador.derrotasTotales() == null) {
                return "No hay un record estructurado disponible para " + nombre + ".";
            }
            int empates = luchador.empatesTotales() == null ? 0 : luchador.empatesTotales();
            return "El record registrado de " + nombre + " es "
                    + luchador.victoriasTotales() + "-" + luchador.derrotasTotales() + "-" + empates + ".";
        }
        if (contieneAlguno(preguntaNormalizada, List.of("victoria", "victorias", "ganado"))) {
            return formatearDatoNumerico(nombre, "victorias", luchador.victoriasTotales());
        }
        if (contieneAlguno(preguntaNormalizada, List.of("derrota", "derrotas", "perdidas"))) {
            return formatearDatoNumerico(nombre, "derrotas", luchador.derrotasTotales());
        }
        if (contieneAlguno(preguntaNormalizada, List.of("empate", "empates"))) {
            return formatearDatoNumerico(nombre, "empates", luchador.empatesTotales());
        }
        if (contieneAlguno(preguntaNormalizada, List.of("ranking", "rankeado", "top"))) {
            return luchador.posicionRanking() == null
                    ? "No hay una posicion de ranking registrada para " + nombre + "."
                    : nombre + " ocupa la posicion " + luchador.posicionRanking() + " del ranking.";
        }
        if (preguntaNormalizada.contains("altura")) {
            return luchador.altura() == null
                    ? "No hay una altura estructurada disponible para " + nombre + "."
                    : nombre + " tiene una altura registrada de " + luchador.altura() + " cm.";
        }
        if (preguntaNormalizada.contains("alcance")) {
            return luchador.alcance() == null
                    ? "No hay un alcance estructurado disponible para " + nombre + "."
                    : nombre + " tiene un alcance registrado de " + luchador.alcance() + " cm.";
        }
        if (contieneAlguno(preguntaNormalizada, List.of("fecha de nacimiento", "nacio"))) {
            return luchador.fechaNacimiento() == null
                    ? "No hay una fecha de nacimiento registrada para " + nombre + "."
                    : nombre + " nacio el " + luchador.fechaNacimiento() + ".";
        }
        if (preguntaNormalizada.contains("nacionalidad")) {
            return formatearDatoTextual(nombre, "nacionalidad", luchador.nacionalidad());
        }
        if (contieneAlguno(preguntaNormalizada, List.of("categoria", "peso"))) {
            return formatearDatoTextual(nombre, "categoria de peso", luchador.nombreCategoriaPeso());
        }
        if (contieneAlguno(preguntaNormalizada, List.of("postura", "guardia"))) {
            return formatearDatoTextual(nombre, "postura", luchador.nombreGuardia());
        }
        if (contieneAlguno(preguntaNormalizada, List.of("campeon", "titulo"))) {
            return luchador.poseeTitulo() == null
                    ? "No hay informacion estructurada sobre el titulo actual de " + nombre + "."
                    : nombre + (luchador.poseeTitulo()
                            ? " figura como campeon actual."
                            : " no figura como campeon actual.");
        }
        if (preguntaNormalizada.contains("estilo")) {
            return formatearDatoTextual(nombre, "estilo", luchador.descripcionEstilosPelea());
        }

        return formatearResultados(List.of(luchador), "Datos estructurados de " + nombre);
    }

    private String formatearDatoNumerico(String nombreLuchador, String campo, Integer valor) {
        return valor == null
                ? "No hay un valor estructurado de " + campo + " disponible para " + nombreLuchador + "."
                : nombreLuchador + " tiene " + valor + " " + campo + " registradas.";
    }

    private String formatearDatoTextual(String nombreLuchador, String campo, String valor) {
        return valor == null || valor.isBlank()
                ? "No hay un valor estructurado de " + campo + " disponible para " + nombreLuchador + "."
                : "La " + campo + " registrada de " + nombreLuchador + " es " + valor + ".";
    }

    private boolean solicitaConteo(String preguntaNormalizada) {
        return contieneAlguno(preguntaNormalizada, List.of("cuantos", "cuantas", "cantidad de"))
                || preguntaNormalizada.contains("numero de peleadores")
                || preguntaNormalizada.contains("numero de luchadores")
                || preguntaNormalizada.contains("total de peleadores")
                || preguntaNormalizada.contains("total de luchadores");
    }

    private boolean esConsultaListadoCompleto(String preguntaNormalizada) {
        return contieneAlguno(preguntaNormalizada, List.of(
                "todos los peleadores", "todos los luchadores",
                "lista completa", "listame", "muestrame",
                "que peleadores conoces", "que luchadores conoces",
                "quienes son los peleadores", "quienes son los luchadores",
                "dame la lista"));
    }

    private ComparacionNumerica extraerComparacionNumerica(String preguntaNormalizada) {
        Integer valor = extraerNumero(preguntaNormalizada);
        if (valor == null) {
            return null;
        }
        if (contieneAlguno(preguntaNormalizada, List.of("al menos", "como minimo", ">="))) {
            return new ComparacionNumerica(OperadorComparacion.MAYOR_O_IGUAL, valor);
        }
        if (contieneAlguno(preguntaNormalizada, List.of("como maximo", "a lo sumo", "<="))) {
            return new ComparacionNumerica(OperadorComparacion.MENOR_O_IGUAL, valor);
        }
        if (contieneAlguno(preguntaNormalizada, List.of("mas de", "mayor que", "superior a", ">"))) {
            return new ComparacionNumerica(OperadorComparacion.MAYOR_QUE, valor);
        }
        if (contieneAlguno(preguntaNormalizada, List.of("menos de", "menor que", "inferior a", "<"))) {
            return new ComparacionNumerica(OperadorComparacion.MENOR_QUE, valor);
        }
        if (contieneAlguno(preguntaNormalizada, List.of("exactamente", "igual a"))
                || preguntaNormalizada.matches(".*\\bcon\\s+\\d+\\s+(victoria|victorias|derrota|derrotas)\\b.*")) {
            return new ComparacionNumerica(OperadorComparacion.IGUAL, valor);
        }
        return null;
    }

    private List<Luchador> buscarPorVictorias(ComparacionNumerica comparacion) {
        return switch (comparacion.operador()) {
            case MAYOR_QUE -> repositorioLuchadores.buscarPorVictoriasMayoresA(comparacion.valor());
            case MAYOR_O_IGUAL -> repositorioLuchadores.buscarPorVictoriasMayoresOIgualesA(comparacion.valor());
            case MENOR_QUE -> repositorioLuchadores.buscarPorVictoriasMenoresA(comparacion.valor());
            case MENOR_O_IGUAL -> repositorioLuchadores.buscarPorVictoriasMenoresOIgualesA(comparacion.valor());
            case IGUAL -> repositorioLuchadores.buscarPorVictoriasTotales(comparacion.valor());
        };
    }

    private List<Luchador> buscarPorDerrotas(ComparacionNumerica comparacion) {
        return switch (comparacion.operador()) {
            case MAYOR_QUE -> repositorioLuchadores.buscarPorDerrotasMayoresA(comparacion.valor());
            case MAYOR_O_IGUAL -> repositorioLuchadores.buscarPorDerrotasMayoresOIgualesA(comparacion.valor());
            case MENOR_QUE -> repositorioLuchadores.buscarPorDerrotasMenoresA(comparacion.valor());
            case MENOR_O_IGUAL -> repositorioLuchadores.buscarPorDerrotasMenoresOIgualesA(comparacion.valor());
            case IGUAL -> repositorioLuchadores.buscarPorDerrotasTotales(comparacion.valor());
        };
    }

    private List<Luchador> buscarPorFiltrosNacionalidad(List<FiltroConsulta> filtros) {
        LinkedHashMap<String, Luchador> coincidencias = new LinkedHashMap<>();
        filtros.stream()
                .flatMap(filtro -> filtro.terminosAlmacenados().stream())
                .distinct()
                .forEach(term -> repositorioLuchadores.buscarPorNacionalidadParcial(term)
                        .forEach(luchador -> coincidencias.putIfAbsent(claveLuchador(luchador), luchador)));
        return new ArrayList<>(coincidencias.values());
    }

    private List<Luchador> buscarPorCategoriasPeso(
            Set<CategoriaPeso> categorias) {
        LinkedHashMap<String, Luchador> coincidencias = new LinkedHashMap<>();
        categorias.stream()
                .map(CategoriaPeso::nombre)
                .forEach(nombre -> repositorioLuchadores
                        .buscarPorCategoriaPeso(nombre)
                        .forEach(luchador -> coincidencias.putIfAbsent(
                                claveLuchador(luchador),
                                luchador)));
        return new ArrayList<>(coincidencias.values());
    }

    private List<Luchador> buscarPorEstilosPelea(
            Set<EstiloPelea> estilos) {
        LinkedHashMap<String, Luchador> coincidencias = new LinkedHashMap<>();
        estilos.stream()
                .map(EstiloPelea::nombre)
                .forEach(nombre -> repositorioLuchadores.buscarPorEstiloPeleaParcial(nombre)
                        .forEach(luchador -> coincidencias.putIfAbsent(claveLuchador(luchador), luchador)));
        return new ArrayList<>(coincidencias.values());
    }

    private List<Luchador> intersectarResultados(List<Luchador> actuales, List<Luchador> siguientes) {
        if (actuales == null) {
            return luchadoresUnicos(siguientes);
        }

        Set<String> permitidos = siguientes.stream()
                .map(this::claveLuchador)
                .collect(java.util.stream.Collectors.toSet());

        return actuales.stream()
                .filter(luchador -> permitidos.contains(claveLuchador(luchador)))
                .toList();
    }

    private List<Luchador> luchadoresUnicos(List<Luchador> luchadores) {
        LinkedHashMap<String, Luchador> unicos = new LinkedHashMap<>();
        luchadores.forEach(luchador -> unicos.putIfAbsent(claveLuchador(luchador), luchador));
        return new ArrayList<>(unicos.values());
    }

    private String claveLuchador(Luchador luchador) {
        if (luchador.idDocumento() != null && !luchador.idDocumento().isBlank()) {
            return luchador.idDocumento();
        }
        if (luchador.id() != null) {
            return luchador.id().toString();
        }
        return normalizar(luchador.nombre());
    }

    private List<FiltroConsulta> extraerFiltros(String preguntaNormalizada, List<FiltroConsulta> filtrosDisponibles) {
        return filtrosDisponibles.stream()
                .filter(filtro -> filtro.terminosConsulta().stream().anyMatch(preguntaNormalizada::contains))
                .toList();
    }

    private String unirEtiquetas(List<FiltroConsulta> filtros) {
        return filtros.stream()
                .map(FiltroConsulta::etiqueta)
                .distinct()
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private String unirCategoriasPeso(Set<CategoriaPeso> categorias) {
        return categorias.stream()
                .map(CategoriaPeso::nombre)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private String unirEstilosPelea(Set<EstiloPelea> estilos) {
        return estilos.stream()
                .map(EstiloPelea::nombre)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private boolean contieneAlguno(String texto, List<String> terminos) {
        return terminos.stream().anyMatch(texto::contains);
    }

    private String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private record FiltroConsulta(String etiqueta, List<String> terminosConsulta, List<String> terminosAlmacenados) {
    }

    private enum OperadorComparacion {
        MAYOR_QUE,
        MAYOR_O_IGUAL,
        MENOR_QUE,
        MENOR_O_IGUAL,
        IGUAL
    }

    private record ComparacionNumerica(OperadorComparacion operador, int valor) {
        private String descripcion() {
            return switch (operador) {
                case MAYOR_QUE -> "mayores que " + valor;
                case MAYOR_O_IGUAL -> "mayores o iguales que " + valor;
                case MENOR_QUE -> "menores que " + valor;
                case MENOR_O_IGUAL -> "menores o iguales que " + valor;
                case IGUAL -> "iguales a " + valor;
            };
        }
    }
    private Integer extraerAnio(String texto) {
        Pattern patron = Pattern.compile("\\b(19|20)\\d{2}\\b");
        Matcher coincidencia = patron.matcher(texto);
        if (coincidencia.find()) {
            return Integer.parseInt(coincidencia.group());
        }
        return null;
    }

    private Integer extraerNumero(String texto) {
        Pattern patron = Pattern.compile("\\b\\d+\\b");
        Matcher coincidencia = patron.matcher(texto);
        if (coincidencia.find()) {
            return Integer.parseInt(coincidencia.group());
        }
        return null;
    }

}
