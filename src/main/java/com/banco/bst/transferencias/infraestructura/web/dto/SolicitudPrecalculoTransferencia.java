package com.banco.bst.transferencias.infraestructura.web.dto;

import com.banco.bst.transferencias.dominio.modelo.Moneda;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Solicitud para precalcular una transferencia interna en BST")
public record SolicitudPrecalculoTransferencia(

        @Schema(description = "Número de cuenta de origen perteneciente al cliente autenticado", example = "1001-0001-0001")
        @NotBlank(message = "La cuenta de origen es obligatoria")
        @Pattern(regexp = "^\\d{4}-\\d{4}-\\d{4}$", message = "La cuenta de origen debe tener el formato XXXX-XXXX-XXXX")
        String cuentaOrigen,

        @Schema(description = "Número de cuenta de destino dentro de BST", example = "1001-0002-0001")
        @NotBlank(message = "La cuenta de destino es obligatoria")
        @Pattern(regexp = "^\\d{4}-\\d{4}-\\d{4}$", message = "La cuenta de destino debe tener el formato XXXX-XXXX-XXXX")
        String cuentaDestino,

        @Schema(description = "Monto a transferir (mayor a 0, hasta 2 decimales)", example = "1500.00")
        @NotNull(message = "El monto es obligatorio")
        @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0")
        @Digits(integer = 10, fraction = 2, message = "El monto puede tener como máximo 10 enteros y 2 decimales")
        BigDecimal monto,

        @Schema(description = "Moneda de la transferencia", example = "BOB")
        @NotNull(message = "La moneda es obligatoria")
        Moneda moneda,

        @Schema(description = "Glosa o concepto de la transferencia", example = "Pago de alquiler marzo")
        @NotBlank(message = "La glosa es obligatoria")
        @Size(min = 3, max = 120, message = "La glosa debe tener entre 3 y 120 caracteres")
        String glosa
) {
}

