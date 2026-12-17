package com.banco.bst.transferencias.infraestructura.web.dto;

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

        @Schema(description = "Moneda de la operación", example = "BOB")
        Moneda moneda,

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
}

