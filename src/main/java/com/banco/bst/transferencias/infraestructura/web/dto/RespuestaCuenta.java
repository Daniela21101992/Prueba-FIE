package com.banco.bst.transferencias.infraestructura.web.dto;

import com.banco.bst.transferencias.dominio.modelo.EstadoCuenta;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resumen de una cuenta bancaria del cliente autenticado")
public record RespuestaCuenta(

        @Schema(description = "Número de cuenta", example = "1001-0001-0001")
        String numeroCuenta,

        @Schema(description = "Identificador del titular", example = "CLI-001")
        String idTitular,

        @Schema(description = "Nombre completo del titular", example = "Juan Pérez Mamani")
        String nombreTitular,

        @Schema(description = "Moneda de la cuenta", example = "BOB")
        Moneda moneda,

        @Schema(description = "Saldo disponible actual", example = "25000.00")
        BigDecimal saldoDisponible,

        @Schema(description = "Estado operativo de la cuenta", example = "ACTIVA")
        EstadoCuenta estado
) {
}

