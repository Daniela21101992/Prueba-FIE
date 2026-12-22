package com.banco.bst.transferencias.infraestructura.web.dto;

import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.dominio.modelo.EstadoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Comprobante de transferencia interna ejecutada para la pantalla de resultado")
public record RespuestaConfirmacionTransferencia(

        @Schema(description = "Identificador único de la transferencia", example = "4a8b1c2d-9f11-4e7a-a123-7b6c5d4e3f2a")
        String idTransferencia,

        @Schema(description = "Número de comprobante bancario", example = "BST-20261216-4A8B1C")
        String numeroComprobante,

        @Schema(description = "Identificador del precálculo confirmado")
        String idPrecalculo,

        @Schema(description = "Estado final de la operación", example = "COMPLETADA")
        EstadoTransferencia estado,

        @Schema(description = "Cuenta de origen", example = "1001-0001-0001")
        String cuentaOrigen,

        @Schema(description = "Cuenta de destino", example = "1001-0002-0001")
        String cuentaDestino,

        @Schema(description = "Titular de la cuenta de destino", example = "María López Quispe")
        String nombreTitularDestino,

        @Schema(description = "Monto transferido", example = "1500.00")
        BigDecimal monto,

        @Schema(description = "Comisión cobrada", example = "0.00")
        BigDecimal comision,

        @Schema(description = "Total debitado de la cuenta origen", example = "1500.00")
        BigDecimal totalDebitar,

        @Schema(description = "Moneda de la cuenta de origen", example = "USD")
        Moneda moneda,

        @Schema(description = "Moneda de la cuenta de destino", example = "BOB")
        Moneda monedaDestino,

        @Schema(description = "Tipo de cambio aplicado en la transferencia", example = "6.86")
        BigDecimal tipoCambio,

        @Schema(description = "Monto acreditado en la cuenta de destino", example = "686.00")
        BigDecimal montoAcreditar,

        @Schema(description = "Glosa o concepto", example = "Pago de alquiler marzo")
        String glosa,

        @Schema(description = "Fecha y hora UTC de ejecución")
        Instant ejecutadoEn,

        @Schema(description = "Saldo disponible resultante en la cuenta origen", example = "23500.00")
        BigDecimal saldoOrigenPosterior,

        @Schema(description = "Indica si la respuesta fue devuelta por reintento idempotente sin repetir el débito", example = "false")
        boolean reintentoIdempotente
) {

    public static RespuestaConfirmacionTransferencia desde(ResultadoConfirmacionTransferencia resultado) {
        return new RespuestaConfirmacionTransferencia(
                resultado.idTransferencia(),
                resultado.numeroComprobante(),
                resultado.idPrecalculo(),
                resultado.estado(),
                resultado.cuentaOrigen(),
                resultado.cuentaDestino(),
                resultado.nombreTitularDestino(),
                resultado.monto(),
                resultado.comision(),
                resultado.totalDebitar(),
                resultado.moneda(),
                resultado.monedaDestino(),
                resultado.tipoCambio(),
                resultado.montoAcreditar(),
                resultado.glosa(),
                resultado.ejecutadoEn(),
                resultado.saldoOrigenPosterior(),
                resultado.reintentoIdempotente()
        );
    }
}

