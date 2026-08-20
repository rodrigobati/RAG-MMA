package com.rag.infraestructura;

import com.rag.aplicacion.puerto.GeneradorVectores;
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
        if (!textos.isEmpty()) {
            String primerTexto = textos.get(0);
            System.out.println(
                    "Primer texto (primeros 100 caracteres): "
                            + (primerTexto.length() > 100
                                    ? primerTexto.substring(0, 100) + "..."
                                    : primerTexto));
        }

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
            float[] primero = resultado.get(0);
            System.out.println(
                    "Dimensiones: " + primero.length
                            + ", primeros 3 valores: ["
                            + primero[0] + ", "
                            + primero[1] + ", "
                            + primero[2] + "]");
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
        return generarVectores(List.of(texto)).get(0);
    }
}
