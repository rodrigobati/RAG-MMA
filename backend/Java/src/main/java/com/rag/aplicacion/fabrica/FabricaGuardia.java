package com.rag.aplicacion.fabrica;

import com.rag.dominio.Guardia;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class FabricaGuardia {

    private final List<DefinicionGuardia> definiciones;

    public FabricaGuardia() {
        definiciones = List.of(
                definir(
                        "Orthodox",
                        "orthodox", "ortodoxo", "ortodoxa", "guardia ortodoxa"),
                definir(
                        "Southpaw",
                        "southpaw", "zurdo", "zurda", "guardia zurda"),
                definir(
                        "Switch",
                        "switch", "cambio de guardia", "guardia cambiante"));
    }

    public Optional<Guardia> crearDesde(String texto) {
        String textoNormalizado = normalizar(texto);
        return definiciones.stream()
                .filter(definicion -> definicion.apareceEn(textoNormalizado))
                .map(DefinicionGuardia::guardia)
                .findFirst();
    }

    public boolean apareceEn(Guardia guardia, String texto) {
        if (guardia == null) {
            return false;
        }

        String textoNormalizado = normalizar(texto);
        return definiciones.stream()
                .filter(definicion -> definicion.guardia().equals(guardia))
                .findFirst()
                .map(definicion -> definicion.apareceEn(textoNormalizado))
                .orElse(false);
    }

    private DefinicionGuardia definir(
            String nombre,
            String... expresiones) {
        return new DefinicionGuardia(
                new Guardia(nombre),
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

    private record DefinicionGuardia(
            Guardia guardia,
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
