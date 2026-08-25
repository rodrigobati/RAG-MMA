package com.rag.configuracion;

import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ClienteQdrant;
import com.rag.infraestructura.ClienteVectoresSemanticos;
import com.rag.infraestructura.ollama.ClienteOllama;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfiguracionAdaptadores {

    @Bean
    public AlmacenDocumental almacenDocumental(
            PropiedadesRag propiedades,
            ClienteHttp clienteHttp) {
        PropiedadesRag.Qdrant qdrant = propiedades.qdrant();
        return new ClienteQdrant(
                qdrant.url(),
                qdrant.coleccion(),
                qdrant.dimensiones(),
                qdrant.distancia(),
                qdrant.umbralPuntuacion(),
                clienteHttp);
    }

    @Bean
    public ClienteVectoresSemanticos clienteVectoresSemanticos(
            PropiedadesRag propiedades,
            ClienteHttp clienteHttp) {
        return new ClienteVectoresSemanticos(
                propiedades.vectores().url(),
                clienteHttp);
    }

    @Bean
    public ClienteOllama clienteOllama(
            PropiedadesRag propiedades,
            ClienteHttp clienteHttp) {
        PropiedadesRag.Ollama ollama = propiedades.ollama();
        return new ClienteOllama(
                clienteHttp,
                ollama.url(),
                ollama.modelo());
    }
}
