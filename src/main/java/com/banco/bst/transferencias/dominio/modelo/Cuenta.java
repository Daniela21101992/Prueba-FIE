package com.banco.bst.transferencias.dominio.modelo;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Entidad de dominio que representa una cuenta bancaria interna en BST.
 */
public class Cuenta {

    private final String numeroCuenta;
    private final String idTitular;
    private final String nombreTitular;
    private final Moneda moneda;
    private Dinero saldo;
    private final EstadoCuenta estado;
    private Dinero montoTransferidoHoy;
    private LocalDate fechaTransferenciaDiaria;

    public Cuenta(
            String numeroCuenta,
            String idTitular,
            String nombreTitular,
            Moneda moneda,
            Dinero saldo,
            EstadoCuenta estado,
            Dinero montoTransferidoHoy,
            LocalDate fechaTransferenciaDiaria
    ) {
        this.numeroCuenta = Objects.requireNonNull(numeroCuenta, "El número de cuenta es obligatorio");
        this.idTitular = Objects.requireNonNull(idTitular, "El identificador del titular es obligatorio");
        this.nombreTitular = Objects.requireNonNull(nombreTitular, "El nombre del titular es obligatorio");
        this.moneda = Objects.requireNonNull(moneda, "La moneda de la cuenta es obligatoria");
        this.saldo = Objects.requireNonNull(saldo, "El saldo inicial es obligatorio");
        this.estado = Objects.requireNonNull(estado, "El estado de la cuenta es obligatorio");
        this.montoTransferidoHoy = montoTransferidoHoy != null ? montoTransferidoHoy : Dinero.cero(moneda);
        this.fechaTransferenciaDiaria = fechaTransferenciaDiaria != null ? fechaTransferenciaDiaria : LocalDate.now();
    }

    public String getNumeroCuenta() {
        return numeroCuenta;
    }

    public String getIdTitular() {
        return idTitular;
    }

    public String getNombreTitular() {
        return nombreTitular;
    }

    public Moneda getMoneda() {
        return moneda;
    }

    public Dinero getSaldo() {
        return saldo;
    }

    public EstadoCuenta getEstado() {
        return estado;
    }

    public boolean estaActiva() {
        return estado == EstadoCuenta.ACTIVA;
    }

    public boolean perteneceA(String idUsuario) {
        return idTitular.equals(idUsuario);
    }

    public boolean tieneSaldoSuficiente(Dinero montoRequerido) {
        return saldo.esMayorOIgualQue(montoRequerido);
    }

    public Dinero obtenerAcumuladoDiario(LocalDate fecha) {
        if (!fecha.equals(fechaTransferenciaDiaria)) {
            return Dinero.cero(moneda);
        }
        return montoTransferidoHoy;
    }

    public void debitar(Dinero totalDebitar, Dinero montoPrincipal, LocalDate fecha) {
        if (!tieneSaldoSuficiente(totalDebitar)) {
            throw new IllegalStateException("Saldo insuficiente para debitar en la cuenta " + numeroCuenta);
        }
        this.saldo = this.saldo.restar(totalDebitar);
        if (!fecha.equals(fechaTransferenciaDiaria)) {
            this.fechaTransferenciaDiaria = fecha;
            this.montoTransferidoHoy = montoPrincipal;
        } else {
            this.montoTransferidoHoy = this.montoTransferidoHoy.sumar(montoPrincipal);
        }
    }

    public void acreditar(Dinero monto) {
        this.saldo = this.saldo.sumar(monto);
    }
}

