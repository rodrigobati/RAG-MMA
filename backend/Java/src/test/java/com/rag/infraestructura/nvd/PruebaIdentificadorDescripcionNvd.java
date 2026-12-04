package com.rag.infraestructura.nvd;

import com.rag.aplicacion.modelo.FragmentoRecuperado;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PruebaIdentificadorDescripcionNvd {
    private IdentificadorDescripcionNvd identificador = new IdentificadorDescripcionNvd();
    private String nvd = "https://nvd.nist.gov/vuln/detail/CVE-2021-44224";

    @Test
    void reconoceInicioYContinuacionDeDescripcionesSinCambiarElPasaje() {
        String inicio = "\"descriptions\" : [{\"lang\":\"en\",\"value\":\"A crafted URI causes a crash.\"";
        String continuacion = "fragmento anterior...\n\"lang\" : \"es\",\n\"value\" : \"Un URI causa un fallo.\"";
        assertTrue(identificador.test(fragmento(nvd, null, inicio)));
        assertTrue(identificador.test(fragmento(nvd, null, continuacion)));
    }

    @Test
    void noConfundeReferenciasMetricasNiEtiquetasCweConUnaDescripcion() {
        for (String texto : new String[]{null, "", "\"url\":\"https://example.invalid/descriptions\"",
                "\"cvssData\":{\"value\":\"5.5\"}", "\"descriptions\": [",
                "\"lang\":\"en\",\"value\":\"CWE-918\"",
                "\"lang\":\"en\",\"value\":\"NVD-CWE-noinfo\"",
                "\"lang\":\"en\",\"value\":\"\""}) {
            assertFalse(identificador.test(fragmento(nvd, null, texto)));
        }
    }

    @Test
    void soloReconoceElFormatoEnDocumentosSinPaginaConReferenciaNvd() {
        String texto = "\"lang\":\"en\",\"value\":\"A description.\"";
        assertFalse(identificador.test(fragmento(nvd, 1, texto)));
        assertFalse(identificador.test(fragmento("aviso.pdf", null, texto)));
        assertFalse(identificador.test(fragmento("https://nvd.nist.gov.example.invalid/vuln/detail/CVE-2021-44224",
                null, texto)));
    }

    private FragmentoRecuperado fragmento(String fuente, Integer pagina, String texto) {
        return new FragmentoRecuperado("punto", "documento", fuente, pagina, 1, 0, 600, 0.8, texto);
    }
}
