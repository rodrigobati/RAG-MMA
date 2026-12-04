package com.rag.aplicacion;

import com.rag.aplicacion.modelo.TipoConsulta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PruebaInterpreteConsultasCve {
    private InterpreteConsultasCve interprete = new InterpreteConsultasCve();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "¿Qué CVE se publicaron después de 2021?|2022-01-01|",
            "CVE publicadas antes de 2021||2021-01-01",
            "CVE publicadas desde 2021|2021-01-01|",
            "CVE publicadas hasta 2021||2022-01-01",
            "CVE publicadas en 2021|2021-01-01|2022-01-01",
            "CVE publicadas el 2021-12-20|2021-12-20|2021-12-21",
            "CVE publicadas después de 2021-12-20|2021-12-21|",
            "CVE publicadas entre 2021-12-20 y 2021-12-21|2021-12-20|2021-12-22",
            "CVE publicadas entre 2021 y 2022|2021-01-01|2023-01-01",
            "CVE modificadas desde 2021-01-01 hasta 2021-12-31|2021-01-01|2022-01-01",
            "CVE publicadas desde 2022 y desde 2021|2022-01-01|",
            "CVE publicadas hasta 2021 y hasta 2022||2022-01-01",
            "CVE publicadas desde 2021 y desde 2022|2022-01-01|",
            "CVE publicadas hasta 2022 y hasta 2021||2022-01-01"
    })
    void interpretaFechasSinConfundirInclusividad(String pregunta, String desde, String hasta) {
        var consulta = interprete.interpretar(pregunta);
        assertTrue(consulta.interpretada());
        assertEquals(desde == null ? null : LocalDate.parse(desde), consulta.desde());
        assertEquals(hasta == null ? null : LocalDate.parse(hasta), consulta.hasta());
    }

    @Test
    void elAnioDelIdentificadorNoSeInterpretaComoFecha() {
        var consulta = interprete.interpretar("Fecha de publicación de cve-2021-44224 y CVE-2026-12345");
        assertTrue(consulta.interpretada());
        assertEquals(List.of("CVE-2021-44224", "CVE-2026-12345"), consulta.idsCve());
        assertNull(consulta.desde());
        assertNull(consulta.hasta());
        assertTrue(interprete.interpretar("CVE modificadas más recientes").descendente());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CVE publicadas después de 2021-02-30", "CVE publicadas entre 2022 y 2021"})
    void rechazaFechasInvalidasEIntervalosInvertidos(String pregunta) {
        assertThrows(IllegalArgumentException.class, () -> interprete.interpretar(pregunta));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CVE publicadas después de ayer", "CVE publicadas entre 2021",
            "CVE con CVSS mayor a 9", "CVE que afectan Apache publicadas en 2021",
            "CVE publicadas y modificadas en 2021", "CVE publicadas en enero de 2021",
            "CVE publicadas en diciembre", "CVE publicadas ayer", "Lista las últimas 3 CVE",
            "CVE publicadas en 2021 o en 2022", "CVE publicadas entre 2021 y 2022 antes de 2023"})
    void noIgnoraFiltrosQueNoSabeInterpretar(String pregunta) {
        assertFalse(interprete.interpretar(pregunta).interpretada());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "De las CVE publicadas antes de 2022, explicá en qué consiste la vulnerabilidad y qué software afecta.",
            "De las CVE publicadas antes de 2022, explicá a qué software afectan.",
            "¿Qué software afectan las CVE publicadas antes de 2022?",
            "¿A qué software afecta cada CVE publicada antes de 2022?",
            "De las CVE publicadas antes de 2022, ¿qué software afecta?",
            "¿Qué software afecta la vulnerabilidad de las CVE publicadas antes de 2022?"
    })
    void unaPreguntaSobreSoftwareNoSeConfundeConUnFiltro(String pregunta) {
        var consulta = interprete.interpretar(pregunta);
        assertTrue(consulta.interpretada());
        assertEquals(LocalDate.of(2022, 1, 1), consulta.hasta());
        assertNull(consulta.desde());
        assertEquals(TipoConsulta.ESTRUCTURADA_SEMANTICA,
                new ServicioClasificacionConsultas(interprete).clasificar(pregunta));
    }

    @Test
    void conservaElIdentificadorYLaFechaAlPreguntarPorElSoftware() {
        String pregunta = "Explicá qué software afecta CVE-2021-44224, publicada antes de 2022.";
        var consulta = interprete.interpretar(pregunta);
        assertTrue(consulta.interpretada());
        assertEquals(List.of("CVE-2021-44224"), consulta.idsCve());
        assertEquals(LocalDate.of(2022, 1, 1), consulta.hasta());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "De las CVE que afectan a Apache publicadas antes de 2022, explicá qué software afectan.",
            "De las CVE publicadas antes de 2022, explicá qué software afectan y analizá las que afectan a Apache.",
            "¿Qué software afectan las CVE de producto Apache publicadas antes de 2022?",
            "Explicá qué software afectan las CVE con CVSS mayor a 9 publicadas antes de 2022.",
            "CVE con software afectado Apache publicadas antes de 2022",
            "Explicá qué software afecta Apache de las CVE publicadas antes de 2022.",
            "Explicá qué software afectan los sistemas Apache de las CVE publicadas antes de 2022."
    })
    void pedirUnaExplicacionNoOcultaUnFiltroNoAdmitido(String pregunta) {
        assertFalse(interprete.interpretar(pregunta).interpretada());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "¿Qué vulnerabilidad describe CVE-2021-44224?|SEMANTICA",
            "¿Qué mitigaciones recomienda el aviso?|SEMANTICA",
            "¿Qué software afecta CVE-2021-44224?|SEMANTICA",
            "¿Qué CVE se publicaron antes de 2022?|ESTRUCTURADA",
            "¿Cuántas CVE se publicaron en 2021?|ESTRUCTURADA",
            "Compará las fechas de publicación de CVE-2021-44224 y CVE-2026-12345|ESTRUCTURADA",
            "Explicá las CVE publicadas después de 2021|ESTRUCTURADA_SEMANTICA",
            "Compará las vulnerabilidades publicadas en 2021|ESTRUCTURADA_SEMANTICA",
            "Analizá el impacto de las CVE modificadas desde 2021|ESTRUCTURADA_SEMANTICA"
    })
    void separaTipoDeConsultaDeModoDocumental(String pregunta, TipoConsulta esperado) {
        assertEquals(esperado, new ServicioClasificacionConsultas(interprete).clasificar(pregunta));
    }
}
