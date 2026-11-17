package com.rag.infraestructura;

import com.rag.aplicacion.puerto.GeneradorVectores;
import com.rag.error.ExcepcionServicioExterno;
import com.rag.infraestructura.vectores.dto.RespuestaVectores;
import com.rag.infraestructura.vectores.dto.SolicitudVectores;

import java.util.List;
import java.util.stream.Collectors;

public class ClienteVectoresSemanticos implements GeneradorVectores {
    private final String url;
    private final ClienteHttp clienteHttp;

    public ClienteVectoresSemanticos(
            String url,
            ClienteHttp clienteHttp) {
        this.url = url;
        this.clienteHttp = clienteHttp;
    }

    @Override
    public List<float[]> generarVectores(List<String> textos) throws Exception {
        System.out.println("\n--- GENERANDO VECTORES SEMÁNTICOS ---");
        System.out.println("Textos por procesar: " + textos.size());
        RespuestaVectores respuesta = clienteHttp.enviarPostJson(
                url,
                new SolicitudVectores(textos),
                RespuestaVectores.class);
        List<float[]> resultado = respuesta.vectores().stream()
                .map(lista -> {
                    float[] vector = new float[lista.size()];
                    for (int indice = 0; indice < lista.size(); indice++) {
                        vector[indice] = lista.get(indice);
                    }
                    return vector;
                })
                .collect(Collectors.toList());

        System.out.println("Vectores generados: " + resultado.size());
        if (!resultado.isEmpty()) {
            System.out.println("Dimensiones: " + resultado.get(0).length);
        }
        System.out.println("--- FIN DE GENERACIÓN DE VECTORES ---\n");
        return resultado;
    }

    @Override
    public float[] generarVector(String texto) throws Exception {
        System.out.println(
                "--- Vector semántico único (texto: "
                        + texto.length()
                        + " caracteres) ---");
        List<float[]> resultado = generarVectores(List.of(texto));
        if (resultado.size() != 1) {
            throw new ExcepcionServicioExterno(
                    "Servicio de vectores", "El servicio de vectores no devolvió un único vector");
        }
        return resultado.get(0);
    }
}
