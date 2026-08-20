package com.rag.aplicacion.fabrica;

import com.rag.dominio.EstiloPelea;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class FabricaEstilosPelea {

    private final List<DefinicionEstiloPelea> definiciones;
    private final EstiloPelea estiloCompleto;

    public FabricaEstilosPelea() {
        DefinicionEstiloPelea grappler = definir(
                "Grappler",
                "grappler", "grappling", "jiu jitsu", "jiu-jitsu", "bjj", "sumision");
        DefinicionEstiloPelea golpeador = definir(
                "Striker",
                "striker", "striking", "golpeo", "boxeo", "kickboxing");
        DefinicionEstiloPelea luchador = definir(
                "Wrestler",
                "wrestler", "wrestling", "lucha libre", "derribos");
        DefinicionEstiloPelea completo = definir(
                "All-around",
                "all-around", "all around", "completo", "completa", "versatil", "mixto");

        definiciones = List.of(grappler, golpeador, luchador, completo);
        estiloCompleto = completo.estilo();
    }

    public Set<EstiloPelea> crearDesde(String texto) {
        String textoNormalizado = normalizar(texto);
        LinkedHashSet<EstiloPelea> estilos = new LinkedHashSet<>();
        definiciones.stream()
                .filter(definicion -> definicion.apareceEn(textoNormalizado))
                .map(DefinicionEstiloPelea::estilo)
                .forEach(estilos::add);
        quitarGeneralizacionRedundante(estilos);
        return Collections.unmodifiableSet(estilos);
    }

    public Set<EstiloPelea> crearRespaldadosPor(
            String estilosExtraidos,
            String textoFuente) {
        Set<EstiloPelea> solicitados = crearDesde(estilosExtraidos);
        Set<EstiloPelea> encontradosEnFuente = crearDesde(textoFuente);
        long estilosConcretosEnFuente = encontradosEnFuente.stream()
                .filter(estilo -> !estilo.equals(estiloCompleto))
                .count();

        LinkedHashSet<EstiloPelea> respaldados = new LinkedHashSet<>();
        for (EstiloPelea estilo : solicitados) {
            if (estilo.equals(estiloCompleto)) {
                if (estilosConcretosEnFuente >= 2) {
                    respaldados.add(estilo);
                }
            } else if (encontradosEnFuente.contains(estilo)) {
                respaldados.add(estilo);
            }
        }

        quitarGeneralizacionRedundante(respaldados);
        return Collections.unmodifiableSet(respaldados);
    }

    private void quitarGeneralizacionRedundante(
            Set<EstiloPelea> estilos) {
        if (estilos.size() > 1) {
            estilos.remove(estiloCompleto);
        }
    }

    private DefinicionEstiloPelea definir(
            String nombre,
            String... expresiones) {
        return new DefinicionEstiloPelea(
                new EstiloPelea(nombre),
                List.of(expresiones));
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(
                        texto == null ? "" : texto,
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private record DefinicionEstiloPelea(
            EstiloPelea estilo,
            List<String> expresiones) {

        private boolean apareceEn(String textoNormalizado) {
            return expresiones.stream()
                    .anyMatch(expresion -> contieneTermino(
                            textoNormalizado,
                            expresion));
        }

        private boolean contieneTermino(
                String texto,
                String termino) {
            return Pattern.compile("(?<![\\p{L}\\p{N}])"
                            + Pattern.quote(termino)
                            + "(?![\\p{L}\\p{N}])")
                    .matcher(texto)
                    .find();
        }
    }
}
