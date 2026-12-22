package com.banco.bst.transferencias.dominio.servicio;

import com.banco.bst.transferencias.dominio.modelo.ConversionMoneda;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.Moneda;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Servicio de dominio puro encargado de calcular el tipo de cambio y el monto a acreditar
 * en transferencias internas multimoneda (BOB <-> USD).
 */
public class ServicioTipoCambio {

    public static final BigDecimal TIPO_CAMBIO_COMPRA_USD_BOB_DEFECTO = new BigDecimal("6.86");
    public static final BigDecimal TIPO_CAMBIO_VENTA_BOB_USD_DEFECTO = new BigDecimal("6.96");

    private final BigDecimal tipoCambioCompraUsdABob;
    private final BigDecimal tipoCambioVentaBobAUsd;

    public ServicioTipoCambio() {
        this(TIPO_CAMBIO_COMPRA_USD_BOB_DEFECTO, TIPO_CAMBIO_VENTA_BOB_USD_DEFECTO);
    }

    public ServicioTipoCambio(BigDecimal tipoCambioCompraUsdABob, BigDecimal tipoCambioVentaBobAUsd) {
        this.tipoCambioCompraUsdABob = Objects.requireNonNull(tipoCambioCompraUsdABob, "Tipo de cambio compra obligatorio")
                .setScale(2, RoundingMode.HALF_UP);
        this.tipoCambioVentaBobAUsd = Objects.requireNonNull(tipoCambioVentaBobAUsd, "Tipo de cambio venta obligatorio")
                .setScale(2, RoundingMode.HALF_UP);
    }

    public ConversionMoneda convertir(Dinero montoOrigen, Moneda monedaDestino) {
        Objects.requireNonNull(montoOrigen, "El monto origen es obligatorio");
        Objects.requireNonNull(monedaDestino, "La moneda destino es obligatoria");

        Moneda monedaOrigen = montoOrigen.getMoneda();
        if (monedaOrigen == monedaDestino) {
            return ConversionMoneda.sinConversion(montoOrigen);
        }

        if (monedaOrigen == Moneda.USD && monedaDestino == Moneda.BOB) {
            BigDecimal convertido = montoOrigen.getMonto()
                    .multiply(tipoCambioCompraUsdABob)
                    .setScale(2, RoundingMode.HALF_UP);
            return ConversionMoneda.de(tipoCambioCompraUsdABob, Dinero.de(convertido, Moneda.BOB));
        }

        if (monedaOrigen == Moneda.BOB && monedaDestino == Moneda.USD) {
            BigDecimal convertido = montoOrigen.getMonto()
                    .divide(tipoCambioVentaBobAUsd, 2, RoundingMode.HALF_UP);
            return ConversionMoneda.de(tipoCambioVentaBobAUsd, Dinero.de(convertido, Moneda.USD));
        }

        throw new IllegalArgumentException("Conversión no soportada: " + monedaOrigen + " -> " + monedaDestino);
    }
}
