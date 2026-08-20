package com.rag.configuracion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.infraestructura.ClienteHttp;
import okhttp3.OkHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration(proxyBeanMethods = false)
public class ConfiguracionHttp {

    @Bean
    public OkHttpClient clienteOkHttp(PropiedadesRag propiedades) {
        PropiedadesRag.Http http = propiedades.http();
        return new OkHttpClient.Builder()
                .connectTimeout(
                        http.tiempoConexion().toMillis(),
                        TimeUnit.MILLISECONDS)
                .readTimeout(
                        http.tiempoLectura().toMillis(),
                        TimeUnit.MILLISECONDS)
                .writeTimeout(
                        http.tiempoEscritura().toMillis(),
                        TimeUnit.MILLISECONDS)
                .build();
    }

    @Bean
    public ClienteHttp clienteHttp(
            OkHttpClient clienteOkHttp,
            ObjectMapper conversorJson) {
        return new ClienteHttp(clienteOkHttp, conversorJson);
    }
}
