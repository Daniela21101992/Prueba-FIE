package com.banco.bst.transferencias.aplicacion.dto;

import com.banco.bst.transferencias.dominio.modelo.Moneda;

import java.math.BigDecimal;

public record ComandoPrecalcularTransferencia(
        String idUsuarioAutenticado,
        String cuentaOrigen,
        String cuentaDestino,
        BigDecimal monto,
        Moneda moneda,
        String glosa
) {
}

