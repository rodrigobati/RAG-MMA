package com.rag.aplicacion.puerto;

import java.util.List;

public interface GeneradorVectores {
    List<float[]> generarVectores(List<String> textos) throws Exception;

    float[] generarVector(String texto) throws Exception;
}
