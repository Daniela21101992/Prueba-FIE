package com.banco.bst.transferencias.infraestructura.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Solicitud para confirmar una transferencia previamente precalculada")
public record SolicitudConfirmacionTransferencia(

        @Schema(description = "Identificador del precálculo obtenido en /precalculo", example = "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f")
        @NotBlank(message = "El idPrecalculo es obligatorio")
        String idPrecalculo,

        @Schema(description = "Código OTP de 6 dígitos (valor válido en demo: 123456)", example = "123456")
        @NotBlank(message = "El código OTP es obligatorio")
        @Pattern(regexp = "^\\d{6}$", message = "El código OTP debe tener exactamente 6 dígitos numéricos")
        String codigoOtp
) {
}

