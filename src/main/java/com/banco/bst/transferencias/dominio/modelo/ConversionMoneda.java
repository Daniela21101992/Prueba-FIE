package com.banco.bst.transferencias.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Objeto de valor inmutable que agrupa el tipo de cambio aplicado y el monto convertido
 * a acreditar en la moneda de la cuenta destino.
 */
public record ConversionMoneda(
        BigDecimal tipoCambio,
        Dinero montoAcreditar
) {

    private static final BigDecimal TIPO_CAMBIO_UNITARIO = new BigDecimal("1.00");

    public ConversionMoneda {
        Objects.requireNonNull(tipoCambio, "El tipo de cambio es obligatorio");
        Objects.requireNonNull(montoAcreditar, "El monto a acreditar es obligatorio");
        if (tipoCambio.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El tipo de cambio debe ser mayor a cero");
        }
        tipoCambio = tipoCambio.setScale(2, RoundingMode.HALF_UP);
    }

    public static ConversionMoneda sinConversion(Dinero monto) {
        return new ConversionMoneda(TIPO_CAMBIO_UNITARIO, monto);
    }

    public static ConversionMoneda de(BigDecimal tipoCambio, Dinero montoAcreditar) {
        return new ConversionMoneda(tipoCambio, montoAcreditar);
    }

    public Moneda monedaDestino() {
        return montoAcreditar.getMoneda();
    }
}

