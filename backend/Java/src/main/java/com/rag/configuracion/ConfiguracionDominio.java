package com.rag.configuracion;

import com.rag.dominio.CriterioPerfilLuchador;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfiguracionDominio {

    @Bean
    public CriterioPerfilLuchador criterioPerfilLuchador() {
        return new CriterioPerfilLuchador();
    }
}
