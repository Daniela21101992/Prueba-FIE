package com.banco.bst.transferencias.aplicacion.dto;

import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.EstadoPrecalculo;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;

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
        Moneda monedaDestino,
        BigDecimal tipoCambio,
        BigDecimal montoAcreditar,
        String glosa,
        BigDecimal saldoDisponibleAntes,
        BigDecimal saldoProyectadoDespues,
        Instant creadoEn,
        Instant expiraEn,
        EstadoPrecalculo estado
) {

    public static ResultadoPrecalculoTransferencia desde(
            PrecalculoTransferencia precalculo,
            Dinero saldoDisponibleAntes,
            Dinero saldoProyectadoDespues
    ) {
        return new ResultadoPrecalculoTransferencia(
                precalculo.getIdPrecalculo(),
                precalculo.getCuentaOrigen(),
                precalculo.getCuentaDestino(),
                precalculo.getNombreTitularDestino(),
                precalculo.getMonto().getMonto(),
                precalculo.getComision().getMonto(),
                precalculo.getTotalDebitar().getMonto(),
                precalculo.getMonto().getMoneda(),
                precalculo.getMonedaDestino(),
                precalculo.getTipoCambio(),
                precalculo.getMontoAcreditar().getMonto(),
                precalculo.getGlosa(),
                saldoDisponibleAntes.getMonto(),
                saldoProyectadoDespues.getMonto(),
                precalculo.getCreadoEn(),
                precalculo.getExpiraEn(),
                precalculo.getEstado()
        );
    }
}
