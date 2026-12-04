package com.rag.aplicacion;

import com.rag.aplicacion.modelo.DocumentoFuente;
import com.rag.aplicacion.puerto.Fuente;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;

/** Coordina la obtención e ingesta sin conocer el protocolo de la fuente. */
@Service
public class ServicioIncorporacionDocumentos {

    private Fuente fuente;
    private ServicioIngesta ingesta;

    public ServicioIncorporacionDocumentos(Fuente fuente, ServicioIngesta ingesta) {
        this.fuente = Objects.requireNonNull(fuente);
        this.ingesta = Objects.requireNonNull(ingesta);
    }

    /** Devuelve el ID indexado; la ausencia no modifica el almacén y los errores se propagan. */
    public Optional<String> incorporar(String identificador) throws Exception {
        if (identificador == null || identificador.isBlank()) {
            throw new IllegalArgumentException("El identificador del documento es obligatorio");
        }
        Optional<DocumentoFuente> documento = fuente.obtenerDocumento(identificador);
        if (documento.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(ingesta.ingerirDocumento(documento.get()));
    }
}
