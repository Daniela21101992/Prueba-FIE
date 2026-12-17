package com.banco.bst.transferencias.aplicacion.dto;

public record ComandoConfirmarTransferencia(
        String idUsuarioAutenticado,
        String idPrecalculo,
        String codigoOtp,
        String claveIdempotencia
) {
}

