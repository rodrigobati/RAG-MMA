package com.rag.configuracion;

import com.rag.aplicacion.modelo.ParametrosIngesta;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfiguracionIngesta {

    @Bean
    public ParametrosIngesta parametrosIngesta(
            PropiedadesRag propiedades) {
        PropiedadesRag.Ingesta ingesta = propiedades.ingesta();
        return new ParametrosIngesta(
                ingesta.tamanioLote(),
                ingesta.tamanioFragmento(),
                ingesta.solapamiento());
    }
}
