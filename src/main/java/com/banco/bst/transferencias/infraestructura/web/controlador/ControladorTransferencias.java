package com.banco.bst.transferencias.infraestructura.web.controlador;

import com.banco.bst.transferencias.aplicacion.dto.ComandoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ComandoPrecalcularTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoPrecalculoTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConsultarTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoPrecalcularTransferencia;
import com.banco.bst.transferencias.dominio.excepcion.ReglaNegocioExcepcion;
import com.banco.bst.transferencias.infraestructura.configuracion.ConfiguracionOpenApi;
import com.banco.bst.transferencias.infraestructura.configuracion.FiltroSeguridadSimulada;
import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaConfirmacionTransferencia;
import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaErrorApi;
import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaPrecalculoTransferencia;
import com.banco.bst.transferencias.infraestructura.web.dto.SolicitudConfirmacionTransferencia;
import com.banco.bst.transferencias.infraestructura.web.dto.SolicitudPrecalculoTransferencia;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/transferencias")
@Tag(name = "Transferencias Internas", description = "Endpoints de precálculo, confirmación y consulta de transferencias internas BST")
@SecurityRequirement(name = ConfiguracionOpenApi.ESQUEMA_AUTENTICACION_BEARER)
public class ControladorTransferencias {

    private static final Logger log = LoggerFactory.getLogger(ControladorTransferencias.class);
    private static final Pattern PATRON_CLAVE_IDEMPOTENCIA = Pattern.compile("^[A-Za-z0-9._-]{8,64}$");
    public static final String ENCABEZADO_IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String ENCABEZADO_REINTENTO_IDEMPOTENTE = "X-Reintento-Idempotente";

    private final CasoUsoPrecalcularTransferencia casoUsoPrecalcular;
    private final CasoUsoConfirmarTransferencia casoUsoConfirmar;
    private final CasoUsoConsultarTransferencia casoUsoConsultar;

    public ControladorTransferencias(
            CasoUsoPrecalcularTransferencia casoUsoPrecalcular,
            CasoUsoConfirmarTransferencia casoUsoConfirmar,
            CasoUsoConsultarTransferencia casoUsoConsultar
    ) {
        this.casoUsoPrecalcular = casoUsoPrecalcular;
        this.casoUsoConfirmar = casoUsoConfirmar;
        this.casoUsoConsultar = casoUsoConsultar;
    }

    @PostMapping("/precalculo")
    @Operation(
            summary = "Precalcular transferencia interna",
            description = "Valida titularidad de cuenta origen, cuentas activas, moneda compatible, límites operativos y saldo disponible; calcula la comisión aplicable y genera un idPrecalculo vigente por 5 minutos."
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = SolicitudPrecalculoTransferencia.class),
                    examples = {
                            @ExampleObject(
                                    name = "Transferencia estándar a tercero (sin comisión)",
                                    value = """
                                            {
                                              "cuentaOrigen": "1001-0001-0001",
                                              "cuentaDestino": "1001-0002-0001",
                                              "monto": 1500.00,
                                              "moneda": "BOB",
                                              "glosa": "Pago de alquiler marzo"
                                            }
                                            """
                            ),
                            @ExampleObject(
                                    name = "Preparar simulación de Timeout Core BST (monto 9999)",
                                    value = """
                                            {
                                              "cuentaOrigen": "1001-0001-0001",
                                              "cuentaDestino": "1001-0002-0001",
                                              "monto": 9999.00,
                                              "moneda": "BOB",
                                              "glosa": "Prueba fallo controlado Core BST"
                                            }
                                            """
                            )
                    }
            )
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Precálculo generado exitosamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RespuestaPrecalculoTransferencia.class),
                            examples = @ExampleObject(
                                    name = "Respuesta 200 OK",
                                    value = """
                                            {
                                              "idPrecalculo": "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f",
                                              "cuentaOrigen": "1001-0001-0001",
                                              "cuentaDestino": "1001-0002-0001",
                                              "nombreTitularDestino": "María López Quispe",
                                              "monto": 1500.00,
                                              "comision": 0.00,
                                              "totalDebitar": 1500.00,
                                              "moneda": "BOB",
                                              "monedaDestino": "BOB",
                                              "tipoCambio": 1.00,
                                              "montoAcreditar": 1500.00,
                                              "glosa": "Pago de alquiler marzo",
                                              "saldoDisponibleAntes": 25000.00,
                                              "saldoProyectadoDespues": 23500.00,
                                              "creadoEn": "2026-12-17T14:40:00Z",
                                              "expiraEn": "2026-12-17T14:45:00Z",
                                              "estado": "PENDIENTE"
                                            }
                                            """
                            )
                    )
            ),
            @ApiResponse(responseCode = "400", description = "Error de validación de campos de entrada",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "401", description = "Token JWT/Bearer ausente o inválido",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "La cuenta origen no pertenece al cliente autenticado",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "404", description = "Cuenta origen o destino inexistente",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "409", description = "Saldo insuficiente en cuenta de origen",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "422", description = "Regla de negocio incumplida (cuenta bloqueada, moneda distinta, misma cuenta o límite excedido)",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "500", description = "Error interno del servicio",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class)))
    })
    public ResponseEntity<RespuestaPrecalculoTransferencia> precalcular(
            @Valid @RequestBody SolicitudPrecalculoTransferencia solicitud,
            HttpServletRequest solicitudHttp
    ) {
        String idUsuarioAutenticado = (String) solicitudHttp.getAttribute(
                FiltroSeguridadSimulada.ATRIBUTO_USUARIO_AUTENTICADO
        );

        ResultadoPrecalculoTransferencia resultado = casoUsoPrecalcular.precalcular(
                new ComandoPrecalcularTransferencia(
                        idUsuarioAutenticado,
                        solicitud.cuentaOrigen(),
                        solicitud.cuentaDestino(),
                        solicitud.monto(),
                        solicitud.moneda(),
                        solicitud.glosa()
                )
        );

        return ResponseEntity.ok(RespuestaPrecalculoTransferencia.desde(resultado));
    }

    @PostMapping("/confirmacion")
    @Operation(
            summary = "Confirmar y ejecutar transferencia interna",
            description = "Confirma un precálculo vigente validando OTP (123456 en demo) e idempotencia mediante Idempotency-Key. Si el monto del precálculo es 9999.00 simula 504 Timeout con Core BST; si es 9998.00 simula 500 Error interno del Core BST sin alterar saldos."
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = SolicitudConfirmacionTransferencia.class),
                    examples = @ExampleObject(
                            name = "Confirmación con OTP válido",
                            value = """
                                    {
                                      "idPrecalculo": "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f",
                                      "codigoOtp": "123456"
                                    }
                                    """
                    )
            )
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Transferencia confirmada exitosamente (o respuesta idempotente de un reintento previo)",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RespuestaConfirmacionTransferencia.class),
                            examples = @ExampleObject(
                                    name = "Respuesta 200 OK",
                                    value = """
                                            {
                                              "idTransferencia": "4a8b1c2d-9f11-4e7a-a123-7b6c5d4e3f2a",
                                              "numeroComprobante": "BST-20261217-4A8B1C",
                                              "idPrecalculo": "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f",
                                              "estado": "COMPLETADA",
                                              "cuentaOrigen": "1001-0001-0001",
                                              "cuentaDestino": "1001-0002-0001",
                                              "nombreTitularDestino": "María López Quispe",
                                              "monto": 1500.00,
                                              "comision": 0.00,
                                              "totalDebitar": 1500.00,
                                              "moneda": "BOB",
                                              "monedaDestino": "BOB",
                                              "tipoCambio": 1.00,
                                              "montoAcreditar": 1500.00,
                                              "glosa": "Pago de alquiler marzo",
                                              "ejecutadoEn": "2026-12-17T14:41:10Z",
                                              "saldoOrigenPosterior": 23500.00,
                                              "reintentoIdempotente": false
                                            }
                                            """
                            )
                    )
            ),
            @ApiResponse(responseCode = "400", description = "Falta encabezado Idempotency-Key o datos inválidos",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "401", description = "Token JWT/Bearer ausente o inválido",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "El precálculo no pertenece al cliente autenticado",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "404", description = "Precálculo o cuenta no encontrada",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "409", description = "Conflicto de idempotencia, precálculo ya confirmado o saldo insuficiente al confirmar",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "422", description = "Precálculo expirado u OTP inválido",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "500", description = "Error técnico interno o fallo del Core BST (ej. monto 9998.00)",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "504", description = "Timeout de comunicación con el Core BST (ej. monto 9999.00)",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class)))
    })
    public ResponseEntity<RespuestaConfirmacionTransferencia> confirmar(
            @Parameter(
                    description = "Clave única de idempotencia generada por el cliente para evitar doble débito ante reintentos",
                    required = true,
                    example = "idem-20261217-0001"
            )
            @RequestHeader("Idempotency-Key") String claveIdempotencia,
            @Valid @RequestBody SolicitudConfirmacionTransferencia solicitud,
            HttpServletRequest solicitudHttp
    ) {
        String claveNormalizada = claveIdempotencia == null ? "" : claveIdempotencia.trim();
        if (claveNormalizada.isEmpty()) {
            throw new ReglaNegocioExcepcion(
                    "CLAVE_IDEMPOTENCIA_INVALIDA",
                    "El encabezado Idempotency-Key no puede estar vacío."
            );
        }
        if (!PATRON_CLAVE_IDEMPOTENCIA.matcher(claveNormalizada).matches()) {
            throw new ReglaNegocioExcepcion(
                    "CLAVE_IDEMPOTENCIA_INVALIDA",
                    "El encabezado Idempotency-Key debe tener entre 8 y 64 caracteres alfanuméricos, puntos o guiones (se recomienda UUID v4)."
            );
        }

        String idUsuarioAutenticado = (String) solicitudHttp.getAttribute(
                FiltroSeguridadSimulada.ATRIBUTO_USUARIO_AUTENTICADO
        );

        ResultadoConfirmacionTransferencia resultado = casoUsoConfirmar.confirmar(
                new ComandoConfirmarTransferencia(
                        idUsuarioAutenticado,
                        solicitud.idPrecalculo(),
                        solicitud.codigoOtp(),
                        claveNormalizada
                )
        );

        log.info("Confirmación de transferencia procesada [idCorrelacion={}, usuario={}, claveIdempotencia={}, idTransferencia={}, reintentoIdempotente={}]",
                solicitudHttp.getAttribute(FiltroSeguridadSimulada.ATRIBUTO_ID_CORRELACION),
                idUsuarioAutenticado,
                claveNormalizada,
                resultado.idTransferencia(),
                resultado.reintentoIdempotente());

        return ResponseEntity.ok()
                .header(ENCABEZADO_IDEMPOTENCY_KEY, claveNormalizada)
                .header(ENCABEZADO_REINTENTO_IDEMPOTENTE, Boolean.toString(resultado.reintentoIdempotente()))
                .body(RespuestaConfirmacionTransferencia.desde(resultado));
    }

    @GetMapping("/{idTransferencia}")
    @Operation(
            summary = "Consultar comprobante de transferencia",
            description = "Retorna el detalle de una transferencia confirmada perteneciente al cliente autenticado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comprobante recuperado exitosamente",
                    content = @Content(schema = @Schema(implementation = RespuestaConfirmacionTransferencia.class))),
            @ApiResponse(responseCode = "401", description = "Token de autenticación ausente o inválido",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "403", description = "La transferencia pertenece a otro cliente",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class))),
            @ApiResponse(responseCode = "404", description = "Transferencia no encontrada",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class)))
    })
    public ResponseEntity<RespuestaConfirmacionTransferencia> consultarPorId(
            @PathVariable String idTransferencia,
            HttpServletRequest solicitudHttp
    ) {
        String idUsuarioAutenticado = (String) solicitudHttp.getAttribute(
                FiltroSeguridadSimulada.ATRIBUTO_USUARIO_AUTENTICADO
        );
        ResultadoConfirmacionTransferencia resultado = casoUsoConsultar.obtenerTransferenciaPorId(
                idTransferencia,
                idUsuarioAutenticado
        );
        return ResponseEntity.ok(RespuestaConfirmacionTransferencia.desde(resultado));
    }
}
