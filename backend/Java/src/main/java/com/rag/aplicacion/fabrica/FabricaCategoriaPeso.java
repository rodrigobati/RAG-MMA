package com.rag.aplicacion.fabrica;

import com.rag.dominio.CategoriaPeso;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class FabricaCategoriaPeso {

    private final List<DefinicionCategoriaPeso> definiciones;

    public FabricaCategoriaPeso() {
        definiciones = List.of(
                definir(
                        "Light Heavyweight",
                        "light heavyweight", "peso semipesado", "semipesado"),
                definir("Strawweight", "strawweight", "peso paja"),
                definir("Flyweight", "flyweight", "peso mosca"),
                definir(
                        "Bantamweight",
                        "bantamweight", "peso gallo", "gallo"),
                definir(
                        "Featherweight",
                        "featherweight", "peso pluma", "pluma"),
                definir(
                        "Lightweight",
                        "lightweight", "peso ligero", "ligero"),
                definir(
                        "Welterweight",
                        "welterweight", "peso welter", "welter"),
                definir("Middleweight", "middleweight", "peso medio"),
                definir("Heavyweight", "heavyweight", "peso pesado"));
    }

    public Optional<CategoriaPeso> crearDesde(String texto) {
        return crearTodasDesde(texto).stream().findFirst();
    }

    public Set<CategoriaPeso> crearTodasDesde(String texto) {
        String textoNormalizado = normalizar(texto);
        LinkedHashSet<CategoriaPeso> categorias = new LinkedHashSet<>();
        definiciones.stream()
                .filter(definicion -> definicion.apareceEn(textoNormalizado))
                .map(DefinicionCategoriaPeso::categoria)
                .forEach(categorias::add);

        quitarPesoPesadoIncluidoEnSemipesado(
                categorias,
                textoNormalizado);
        return Collections.unmodifiableSet(categorias);
    }

    public boolean apareceEn(
            CategoriaPeso categoria,
            String texto) {
        if (categoria == null) {
            return false;
        }
        String textoNormalizado = normalizar(texto);
        return definiciones.stream()
                .filter(definicion -> definicion.categoria().equals(categoria))
                .findFirst()
                .map(definicion -> definicion.apareceEn(textoNormalizado))
                .orElse(false);
    }

    private DefinicionCategoriaPeso definir(
            String nombre,
            String... expresiones) {
        return new DefinicionCategoriaPeso(
                new CategoriaPeso(nombre),
                List.of(expresiones));
    }

    private void quitarPesoPesadoIncluidoEnSemipesado(
            Set<CategoriaPeso> categorias,
            String textoNormalizado) {
        CategoriaPeso semipesado = categoriaPorNombre("Light Heavyweight");
        CategoriaPeso pesado = categoriaPorNombre("Heavyweight");
        if (!categorias.contains(semipesado)
                || !categorias.contains(pesado)) {
            return;
        }

        String sinSemipesado = textoNormalizado
                .replace("light heavyweight", "")
                .replace("peso semipesado", "")
                .replace("semipesado", "");
        if (!apareceEn(pesado, sinSemipesado)) {
            categorias.remove(pesado);
        }
    }

    private CategoriaPeso categoriaPorNombre(String nombre) {
        return definiciones.stream()
                .map(DefinicionCategoriaPeso::categoria)
                .filter(categoria -> categoria.nombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(
                        texto == null ? "" : texto,
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private record DefinicionCategoriaPeso(
            CategoriaPeso categoria,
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
