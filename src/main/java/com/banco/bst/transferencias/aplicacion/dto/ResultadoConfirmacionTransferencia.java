package com.banco.bst.transferencias.aplicacion.dto;

import com.banco.bst.transferencias.dominio.modelo.EstadoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import com.banco.bst.transferencias.dominio.modelo.Transferencia;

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
        Moneda monedaDestino,
        BigDecimal tipoCambio,
        BigDecimal montoAcreditar,
        String glosa,
        Instant ejecutadoEn,
        BigDecimal saldoOrigenPosterior,
        boolean reintentoIdempotente
) {

    public static ResultadoConfirmacionTransferencia desde(
            Transferencia transferencia,
            boolean reintentoIdempotente
    ) {
        return new ResultadoConfirmacionTransferencia(
                transferencia.getIdTransferencia(),
                transferencia.getNumeroComprobante(),
                transferencia.getIdPrecalculo(),
                transferencia.getEstado(),
                transferencia.getCuentaOrigen(),
                transferencia.getCuentaDestino(),
                transferencia.getNombreTitularDestino(),
                transferencia.getMonto().getMonto(),
                transferencia.getComision().getMonto(),
                transferencia.getTotalDebitar().getMonto(),
                transferencia.getMonto().getMoneda(),
                transferencia.getMonedaDestino(),
                transferencia.getTipoCambio(),
                transferencia.getMontoAcreditar().getMonto(),
                transferencia.getGlosa(),
                transferencia.getEjecutadoEn(),
                transferencia.getSaldoOrigenPosterior().getMonto(),
                reintentoIdempotente
        );
    }
}
