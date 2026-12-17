package com.banco.bst.transferencias.aplicacion.dto;

import com.banco.bst.transferencias.dominio.modelo.EstadoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Moneda;

import java.math.BigDecimal;
import java.time.Instant;

public record ResultadoConfirmacionTransferencia(
        String idTransferencia,
        String numeroComprobante,
        String idPrecalculo,
        EstadoTransferencia estado,
        String cuentaOrigen,
        String cuentaDestino,
        String nombreTitularDestino,
        BigDecimal monto,
        BigDecimal comision,
        BigDecimal totalDebitar,
        Moneda moneda,
        String glosa,
        Instant ejecutadoEn,
        BigDecimal saldoOrigenPosterior,
        boolean reintentoIdempotente
) {
}

