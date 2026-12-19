package com.rag.configuracion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.aplicacion.ServicioRecuperacionDocumental;
import com.rag.aplicacion.modelo.ModoRecuperacion;
import com.rag.aplicacion.modelo.TipoPuntuacion;
import com.rag.aplicacion.puerto.AlmacenDocumental;
import com.rag.aplicacion.puerto.Fuente;
import com.rag.aplicacion.puerto.CatalogoCve;
import com.rag.infraestructura.CatalogoCveSql;
import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.aplicacion.puerto.ModeloLenguaje;
import com.rag.infraestructura.ClienteHttp;
import com.rag.infraestructura.ClienteQdrant;
import com.rag.infraestructura.ClienteVectoresSemanticos;
import com.rag.infraestructura.gemini.ClienteGemini;
import com.rag.infraestructura.codex.ClienteCodex;
import com.rag.infraestructura.nvd.FuenteNvd;
import com.rag.infraestructura.nvd.IdentificadorDescripcionNvd;
import com.rag.infraestructura.ollama.ClienteOllama;
import com.rag.infraestructura.openai.ClienteOpenAI;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfiguracionAdaptadores {

    @Bean
    public CatalogoCve catalogoCve(PropiedadesRag propiedades,
            @Value("${rag.catalogo.url:jdbc:h2:file:./datos/catalogo-cve}") String url) {
        return new CatalogoCveSql(url, propiedades.qdrant().coleccion());
    }

    @Bean
    public Fuente fuenteNvd(
            ClienteHttp clienteHttp,
            @Value("${rag.fuentes.nvd.url:https://services.nvd.nist.gov/rest/json/cves/2.0}") String url) {
        return new FuenteNvd(clienteHttp, url);
    }

    @Bean
    public AlmacenDocumental almacenDocumental(
            PropiedadesRag propiedades,
            ClienteHttp clienteHttp) {
        PropiedadesRag.Qdrant qdrant = propiedades.qdrant();
        PropiedadesRag.Recuperacion recuperacion = propiedades.recuperacion();
        return new ClienteQdrant(
                qdrant.url(),
                qdrant.coleccion(),
                qdrant.dimensiones(),
                qdrant.distancia(),
                qdrant.umbralPuntuacion(),
                true,
                recuperacion.saturacionBm25(),
                recuperacion.normalizacionBm25(),
                recuperacion.tiempoQdrantSegundos(),
                clienteHttp);
    }

    @Bean
    public ServicioRecuperacionDocumental servicioRecuperacionDocumental(
            PropiedadesRag propiedades, AlmacenDocumental almacen, GeneradorVectores vectores) {
        PropiedadesRag.Recuperacion recuperacion = propiedades.recuperacion();
        TipoPuntuacion tipoVectorial = "Cosine".equalsIgnoreCase(propiedades.qdrant().distancia())
                ? TipoPuntuacion.SIMILITUD_COSENO : TipoPuntuacion.VECTORIAL;
        return new ServicioRecuperacionDocumental(vectores, almacen, recuperacion.modo(),
                tipoVectorial, recuperacion.limiteVectorial(), recuperacion.limiteLexico(),
                recuperacion.constanteRrf(), new IdentificadorDescripcionNvd());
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
    public ModeloLenguaje modeloLenguaje(
            PropiedadesRag propiedades,
            ClienteHttp clienteHttp,
            OkHttpClient clienteOkHttp,
            ObjectMapper conversorJson,
            @Value("${OPENAI_API_KEY:}") String claveOpenAI,
            @Value("${GEMINI_API_KEY:}") String claveGemini,
            @Value("${rag.codex.url:http://localhost:11435/generar}") String urlCodex,
            @Value("${RAG_CODEX_TOKEN:}") String tokenCodex) {
        PropiedadesRag.Ollama ollama = propiedades.ollama();
        return switch (propiedades.proveedorLlm()) {
            case OLLAMA -> new ClienteOllama(clienteHttp, ollama.url(), ollama.modelo());
            case OPENAI -> new ClienteOpenAI(
                    clienteOkHttp, conversorJson, propiedades.modeloOpenai(), claveOpenAI);
            case GEMINI -> new ClienteGemini(
                    clienteOkHttp, conversorJson, propiedades.modeloGemini(), claveGemini);
            case CODEX -> new ClienteCodex(clienteOkHttp, conversorJson, urlCodex, tokenCodex);
        };
    }
}
