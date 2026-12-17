package com.banco.bst.transferencias.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Objeto de valor inmutable que representa un monto monetario con moneda y precisión de 2 decimales.
 */
public final class Dinero {

    private final BigDecimal monto;
    private final Moneda moneda;

    private Dinero(BigDecimal monto, Moneda moneda) {
        Objects.requireNonNull(monto, "El monto no puede ser nulo");
        Objects.requireNonNull(moneda, "La moneda no puede ser nula");
        this.monto = monto.setScale(2, RoundingMode.HALF_UP);
        this.moneda = moneda;
    }

    public static Dinero de(BigDecimal monto, Moneda moneda) {
        return new Dinero(monto, moneda);
    }

    public static Dinero cero(Moneda moneda) {
        return new Dinero(BigDecimal.ZERO, moneda);
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public Moneda getMoneda() {
        return moneda;
    }

    public boolean esMayorQue(Dinero otro) {
        validarMismaMoneda(otro);
        return this.monto.compareTo(otro.monto) > 0;
    }

    public boolean esMayorOIgualQue(Dinero otro) {
        validarMismaMoneda(otro);
        return this.monto.compareTo(otro.monto) >= 0;
    }

    public boolean esMenorQue(Dinero otro) {
        validarMismaMoneda(otro);
        return this.monto.compareTo(otro.monto) < 0;
    }

    public Dinero sumar(Dinero otro) {
        validarMismaMoneda(otro);
        return new Dinero(this.monto.add(otro.monto), this.moneda);
    }

    public Dinero restar(Dinero otro) {
        validarMismaMoneda(otro);
        return new Dinero(this.monto.subtract(otro.monto), this.moneda);
    }

    private void validarMismaMoneda(Dinero otro) {
        Objects.requireNonNull(otro, "El monto a operar no puede ser nulo");
        if (this.moneda != otro.moneda) {
            throw new IllegalArgumentException(
                    "No se pueden operar montos de monedas distintas: " + this.moneda + " vs " + otro.moneda
            );
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Dinero dinero)) return false;
        return monto.compareTo(dinero.monto) == 0 && moneda == dinero.moneda;
    }

    @Override
    public int hashCode() {
        return Objects.hash(monto.stripTrailingZeros(), moneda);
    }

    @Override
    public String toString() {
        return monto.toPlainString() + " " + moneda;
    }
}

