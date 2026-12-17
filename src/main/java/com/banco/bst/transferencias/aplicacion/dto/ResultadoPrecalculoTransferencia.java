package com.banco.bst.transferencias.aplicacion.dto;

import com.banco.bst.transferencias.dominio.modelo.EstadoPrecalculo;
import com.banco.bst.transferencias.dominio.modelo.Moneda;

import java.math.BigDecimal;
import java.time.Instant;

public record ResultadoPrecalculoTransferencia(
        String idPrecalculo,
        String cuentaOrigen,
        String cuentaDestino,
        String nombreTitularDestino,
        BigDecimal monto,
        BigDecimal comision,
        BigDecimal totalDebitar,
        Moneda moneda,
        String glosa,
        BigDecimal saldoDisponibleAntes,
        BigDecimal saldoProyectadoDespues,
        Instant creadoEn,
        Instant expiraEn,
        EstadoPrecalculo estado
) {
}

