package com.rag.infraestructura.nvd;

import com.rag.aplicacion.modelo.FragmentoRecuperado;

import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Reconoce indicios de descripción en los pasajes del JSON NVD conservado, sin reescribirlos. */
public class IdentificadorDescripcionNvd implements Predicate<FragmentoRecuperado> {
    private Pattern referencia = Pattern.compile("https://nvd\\.nist\\.gov/vuln/detail/CVE-[0-9]{4}-[0-9]{4,}");
    private Pattern seccion = Pattern.compile("\"(?:descriptions|lang)\"\\s*:");
    private Pattern valor = Pattern.compile("\"value\"\\s*:\\s*\"(?!(?:CWE-|NVD-CWE-))[^\"\\s]");

    @Override
    public boolean test(FragmentoRecuperado fragmento) {
        return fragmento.pagina() == null
                && referencia.matcher(fragmento.nombreFuente()).matches()
                && fragmento.texto() != null
                && seccion.matcher(fragmento.texto()).find()
                && valor.matcher(fragmento.texto()).find();
    }
}
