package com.banco.bst.transferencias.aplicacion.dto;

import com.banco.bst.transferencias.dominio.modelo.EstadoCuenta;
import com.banco.bst.transferencias.dominio.modelo.Moneda;

import java.math.BigDecimal;

public record ResumenCuenta(
        String numeroCuenta,
        String idTitular,
        String nombreTitular,
        Moneda moneda,
        BigDecimal saldoDisponible,
        EstadoCuenta estado
) {
}

