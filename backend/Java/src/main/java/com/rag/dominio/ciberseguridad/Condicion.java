package com.rag.dominio.ciberseguridad;

/** Una condición requerida delega su comprobación en el contexto del escenario. */
public interface Condicion {

    TipoCondicion tipo();

    ResultadoVerificacion verificar(Contexto contexto);
}
