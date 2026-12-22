package com.banco.bst.transferencias.infraestructura.web.dto;

import com.banco.bst.transferencias.aplicacion.dto.ResultadoPrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.EstadoPrecalculo;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Resultado del precálculo de transferencia para la pantalla de confirmación")
public record RespuestaPrecalculoTransferencia(

        @Schema(description = "Identificador único del precálculo (cotización)", example = "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f")
        String idPrecalculo,

        @Schema(description = "Número de cuenta de origen", example = "1001-0001-0001")
        String cuentaOrigen,

        @Schema(description = "Número de cuenta de destino", example = "1001-0002-0001")
        String cuentaDestino,

        @Schema(description = "Nombre del titular de la cuenta de destino", example = "María López Quispe")
        String nombreTitularDestino,

        @Schema(description = "Monto neto a transferir", example = "1500.00")
        BigDecimal monto,

        @Schema(description = "Comisión aplicable a la operación", example = "0.00")
        BigDecimal comision,

        @Schema(description = "Monto total a debitar (monto + comisión)", example = "1500.00")
        BigDecimal totalDebitar,

        @Schema(description = "Moneda de la cuenta de origen", example = "USD")
        Moneda moneda,

        @Schema(description = "Moneda de la cuenta de destino", example = "BOB")
        Moneda monedaDestino,

        @Schema(description = "Tipo de cambio aplicado (1.00 si ambas cuentas tienen la misma moneda)", example = "6.86")
        BigDecimal tipoCambio,

        @Schema(description = "Monto convertido a acreditar en la cuenta de destino", example = "686.00")
        BigDecimal montoAcreditar,

        @Schema(description = "Glosa o concepto", example = "Pago de alquiler marzo")
        String glosa,

        @Schema(description = "Saldo disponible actual en cuenta de origen", example = "25000.00")
        BigDecimal saldoDisponibleAntes,

        @Schema(description = "Saldo proyectado luego de confirmar la transferencia", example = "23500.00")
        BigDecimal saldoProyectadoDespues,

        @Schema(description = "Fecha y hora UTC de generación del precálculo")
        Instant creadoEn,

        @Schema(description = "Fecha y hora UTC de expiración del precálculo")
        Instant expiraEn,

        @Schema(description = "Estado del precálculo", example = "PENDIENTE")
        EstadoPrecalculo estado
) {

    public static RespuestaPrecalculoTransferencia desde(ResultadoPrecalculoTransferencia resultado) {
        return new RespuestaPrecalculoTransferencia(
                resultado.idPrecalculo(),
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
                resultado.saldoDisponibleAntes(),
                resultado.saldoProyectadoDespues(),
                resultado.creadoEn(),
                resultado.expiraEn(),
                resultado.estado()
        );
    }
}

