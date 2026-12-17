package com.banco.bst.transferencias.infraestructura.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Formato estandarizado de respuesta de error de la API BST")
public record RespuestaErrorApi(

        @Schema(description = "Fecha y hora UTC del error")
        Instant fechaHora,

        @Schema(description = "Código de estado HTTP", example = "422")
        int estadoHttp,

        @Schema(description = "Código de error de negocio legible por máquina", example = "SALDO_INSUFICIENTE")
        String codigoError,

        @Schema(description = "Mensaje descriptivo para pantalla o soporte", example = "Saldo insuficiente en la cuenta de origen.")
        String mensaje,

        @Schema(description = "Ruta HTTP invocada", example = "/api/v1/transferencias/precalcular")
        String ruta,

        @Schema(description = "Identificador de correlación para trazabilidad en logs", example = "corr-1a2b3c4d")
        String idCorrelacion,

        @Schema(description = "Detalle de errores de validación por campo (cuando aplica)")
        List<ErrorValidacionCampo> erroresCampos
) {

    @Schema(description = "Error de validación de un campo específico de la solicitud")
    public record ErrorValidacionCampo(
            @Schema(description = "Nombre del campo inválido", example = "monto")
            String campo,

            @Schema(description = "Detalle de la restricción incumplida", example = "El monto debe ser mayor a 0")
            String mensaje
    ) {
    }
}

