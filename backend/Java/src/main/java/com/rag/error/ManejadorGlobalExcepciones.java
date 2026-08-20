package com.rag.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.time.Instant;

@RestControllerAdvice
public class ManejadorGlobalExcepciones {
    private static final Logger REGISTRO = LoggerFactory.getLogger(ManejadorGlobalExcepciones.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorApi> manejarValidacion(
            MethodArgumentNotValidException excepcion,
            HttpServletRequest solicitud) {
        String mensaje = excepcion.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("La solicitud contiene valores inválidos");
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "ERROR_VALIDACION",
                mensaje,
                solicitud);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ErrorApi> manejarSolicitudInvalida(
            Exception excepcion,
            HttpServletRequest solicitud) {
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "SOLICITUD_INVALIDA",
                "La solicitud es inválida o está incompleta",
                solicitud);
    }

    @ExceptionHandler({IllegalArgumentException.class, ConstraintViolationException.class})
    public ResponseEntity<ErrorApi> manejarArgumentoInvalido(
            Exception excepcion,
            HttpServletRequest solicitud) {
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "ERROR_VALIDACION",
                excepcion.getMessage(),
                solicitud);
    }

    @ExceptionHandler(ExcepcionRecursoNoEncontrado.class)
    public ResponseEntity<ErrorApi> manejarNoEncontrado(
            ExcepcionRecursoNoEncontrado excepcion,
            HttpServletRequest solicitud) {
        return construirRespuesta(
                HttpStatus.NOT_FOUND,
                "RECURSO_NO_ENCONTRADO",
                excepcion.getMessage(),
                solicitud);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorApi> manejarArchivoDemasiadoGrande(
            MaxUploadSizeExceededException excepcion,
            HttpServletRequest solicitud) {
        return construirRespuesta(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "ARCHIVO_DEMASIADO_GRANDE",
                "El archivo excede el tamaño permitido",
                solicitud);
    }

    @ExceptionHandler(ExcepcionServicioExterno.class)
    public ResponseEntity<ErrorApi> manejarDependencia(
            ExcepcionServicioExterno excepcion,
            HttpServletRequest solicitud) {
        REGISTRO.error(
                "Falló la dependencia externa {}",
                excepcion.servicio(),
                excepcion);
        return construirRespuesta(
                HttpStatus.SERVICE_UNAVAILABLE,
                "DEPENDENCIA_NO_DISPONIBLE",
                excepcion.getMessage(),
                solicitud);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorApi> manejarBaseDatos(
            DataAccessException excepcion,
            HttpServletRequest solicitud) {
        REGISTRO.error("Falló el acceso a la base de datos", excepcion);
        return construirRespuesta(
                HttpStatus.SERVICE_UNAVAILABLE,
                "BASE_DATOS_NO_DISPONIBLE",
                "La base de datos no está disponible",
                solicitud);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorApi> manejarInesperado(
            Exception excepcion,
            HttpServletRequest solicitud) {
        REGISTRO.error("Error no controlado", excepcion);
        return construirRespuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERROR_INTERNO",
                "Ocurrió un error interno inesperado",
                solicitud);
    }

    private ResponseEntity<ErrorApi> construirRespuesta(
            HttpStatus estado,
            String codigo,
            String mensaje,
            HttpServletRequest solicitud) {
        ErrorApi error = new ErrorApi(
                Instant.now(),
                estado.value(),
                estado.getReasonPhrase(),
                codigo,
                mensaje,
                solicitud.getRequestURI());
        return ResponseEntity.status(estado).body(error);
    }
}
