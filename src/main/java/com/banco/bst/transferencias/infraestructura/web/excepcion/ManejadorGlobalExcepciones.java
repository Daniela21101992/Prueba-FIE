package com.banco.bst.transferencias.infraestructura.web.excepcion;

import com.banco.bst.transferencias.dominio.excepcion.AutorizacionDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ConflictoDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ErrorCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.RecursoNoEncontradoExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ReglaNegocioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.TimeoutCoreBstExcepcion;
import com.banco.bst.transferencias.infraestructura.configuracion.FiltroSeguridadSimulada;
import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaErrorApi;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

/**
 * Manejador global de errores HTTP que traduce validaciones y excepciones del dominio
 * (incluidos 400, 401/403, 404, 409, 422, 500 y 504) a respuestas estandarizadas.
 */
@RestControllerAdvice
public class ManejadorGlobalExcepciones {

    private static final Logger log = LoggerFactory.getLogger(ManejadorGlobalExcepciones.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespuestaErrorApi> manejarValidacion(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        List<RespuestaErrorApi.ErrorValidacionCampo> erroresCampos = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> new RespuestaErrorApi.ErrorValidacionCampo(
                        err.getField(),
                        err.getDefaultMessage() != null ? err.getDefaultMessage() : "Valor inválido"
                ))
                .toList();

        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "ERROR_VALIDACION",
                "Los datos enviados contienen errores de validación.",
                request,
                erroresCampos
        );
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<RespuestaErrorApi> manejarEncabezadoFaltante(
            MissingRequestHeaderException ex,
            HttpServletRequest request
    ) {
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "ENCABEZADO_OBLIGATORIO_FALTANTE",
                "Falta el encabezado obligatorio: " + ex.getHeaderName(),
                request,
                List.of()
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<RespuestaErrorApi> manejarCuerpoInvalido(
            HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "CUERPO_SOLICITUD_INVALIDO",
                "El cuerpo JSON de la solicitud es inválido o contiene tipos de datos no soportados.",
                request,
                List.of()
        );
    }

    @ExceptionHandler(AutorizacionDominioExcepcion.class)
    public ResponseEntity<RespuestaErrorApi> manejarAutorizacion(
            AutorizacionDominioExcepcion ex,
            HttpServletRequest request
    ) {
        return construirRespuesta(HttpStatus.FORBIDDEN, ex.getCodigoError(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(RecursoNoEncontradoExcepcion.class)
    public ResponseEntity<RespuestaErrorApi> manejarNoEncontrado(
            RecursoNoEncontradoExcepcion ex,
            HttpServletRequest request
    ) {
        return construirRespuesta(HttpStatus.NOT_FOUND, ex.getCodigoError(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(ConflictoDominioExcepcion.class)
    public ResponseEntity<RespuestaErrorApi> manejarConflicto(
            ConflictoDominioExcepcion ex,
            HttpServletRequest request
    ) {
        return construirRespuesta(HttpStatus.CONFLICT, ex.getCodigoError(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(ReglaNegocioExcepcion.class)
    public ResponseEntity<RespuestaErrorApi> manejarReglaNegocio(
            ReglaNegocioExcepcion ex,
            HttpServletRequest request
    ) {
        return construirRespuesta(HttpStatus.UNPROCESSABLE_ENTITY, ex.getCodigoError(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(TimeoutCoreBstExcepcion.class)
    public ResponseEntity<RespuestaErrorApi> manejarTimeoutCoreBst(
            TimeoutCoreBstExcepcion ex,
            HttpServletRequest request
    ) {
        String idCorrelacion = obtenerIdCorrelacion(request);
        log.warn("Timeout con Core BST [idCorrelacion={}, codigoError={}, ruta={}]",
                idCorrelacion, ex.getCodigoError(), request.getRequestURI());
        return construirRespuesta(HttpStatus.GATEWAY_TIMEOUT, ex.getCodigoError(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(ErrorCoreBstExcepcion.class)
    public ResponseEntity<RespuestaErrorApi> manejarErrorCoreBst(
            ErrorCoreBstExcepcion ex,
            HttpServletRequest request
    ) {
        String idCorrelacion = obtenerIdCorrelacion(request);
        log.error("Error técnico en Core BST [idCorrelacion={}, codigoError={}, ruta={}]",
                idCorrelacion, ex.getCodigoError(), request.getRequestURI());
        return construirRespuesta(HttpStatus.INTERNAL_SERVER_ERROR, ex.getCodigoError(), ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespuestaErrorApi> manejarErrorInesperado(
            Exception ex,
            HttpServletRequest request
    ) {
        String idCorrelacion = obtenerIdCorrelacion(request);
        log.error("Error no controlado [idCorrelacion={}, ruta={}]", idCorrelacion, request.getRequestURI(), ex);
        return construirRespuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERROR_INTERNO",
                "Ocurrió un error interno procesando la operación. Use el idCorrelacion para soporte.",
                request,
                List.of()
        );
    }

    private ResponseEntity<RespuestaErrorApi> construirRespuesta(
            HttpStatus estadoHttp,
            String codigoError,
            String mensaje,
            HttpServletRequest request,
            List<RespuestaErrorApi.ErrorValidacionCampo> erroresCampos
    ) {
        RespuestaErrorApi cuerpo = new RespuestaErrorApi(
                Instant.now(),
                estadoHttp.value(),
                codigoError,
                mensaje,
                request.getRequestURI(),
                obtenerIdCorrelacion(request),
                erroresCampos
        );
        return ResponseEntity.status(estadoHttp).body(cuerpo);
    }

    private String obtenerIdCorrelacion(HttpServletRequest request) {
        Object atributo = request.getAttribute(FiltroSeguridadSimulada.ATRIBUTO_ID_CORRELACION);
        return atributo != null ? atributo.toString() : "N/A";
    }
}
