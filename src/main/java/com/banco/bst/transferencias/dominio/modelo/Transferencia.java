package com.banco.bst.transferencias.dominio.modelo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Entidad que representa una transferencia interna confirmada y persistida en BST.
 */
public class Transferencia {

    private final String idTransferencia;
    private final String numeroComprobante;
    private final String idPrecalculo;
    private final String claveIdempotencia;
    private final String idUsuarioSolicitante;
    private final String cuentaOrigen;
    private final String cuentaDestino;
    private final String nombreTitularDestino;
    private final Dinero monto;
    private final Dinero comision;
    private final Dinero totalDebitar;
    private final ConversionMoneda conversion;
    private final String glosa;
    private final EstadoTransferencia estado;
    private final Instant ejecutadoEn;
    private final Dinero saldoOrigenPosterior;

    public Transferencia(
            String idTransferencia,
            String numeroComprobante,
            String idPrecalculo,
            String claveIdempotencia,
            String idUsuarioSolicitante,
            String cuentaOrigen,
            String cuentaDestino,
            String nombreTitularDestino,
            Dinero monto,
            Dinero comision,
            Dinero totalDebitar,
            String glosa,
            EstadoTransferencia estado,
            Instant ejecutadoEn,
            Dinero saldoOrigenPosterior
    ) {
        this(
                idTransferencia,
                numeroComprobante,
                idPrecalculo,
                claveIdempotencia,
                idUsuarioSolicitante,
                cuentaOrigen,
                cuentaDestino,
                nombreTitularDestino,
                monto,
                comision,
                totalDebitar,
                ConversionMoneda.sinConversion(monto),
                glosa,
                estado,
                ejecutadoEn,
                saldoOrigenPosterior
        );
    }

    public Transferencia(
            String idTransferencia,
            String numeroComprobante,
            String idPrecalculo,
            String claveIdempotencia,
            String idUsuarioSolicitante,
            String cuentaOrigen,
            String cuentaDestino,
            String nombreTitularDestino,
            Dinero monto,
            Dinero comision,
            Dinero totalDebitar,
            ConversionMoneda conversion,
            String glosa,
            EstadoTransferencia estado,
            Instant ejecutadoEn,
            Dinero saldoOrigenPosterior
    ) {
        this.idTransferencia = Objects.requireNonNull(idTransferencia);
        this.numeroComprobante = Objects.requireNonNull(numeroComprobante);
        this.idPrecalculo = Objects.requireNonNull(idPrecalculo);
        this.claveIdempotencia = Objects.requireNonNull(claveIdempotencia);
        this.idUsuarioSolicitante = Objects.requireNonNull(idUsuarioSolicitante);
        this.cuentaOrigen = Objects.requireNonNull(cuentaOrigen);
        this.cuentaDestino = Objects.requireNonNull(cuentaDestino);
        this.nombreTitularDestino = Objects.requireNonNull(nombreTitularDestino);
        this.monto = Objects.requireNonNull(monto);
        this.comision = Objects.requireNonNull(comision);
        this.totalDebitar = Objects.requireNonNull(totalDebitar);
        this.conversion = Objects.requireNonNull(conversion);
        this.glosa = Objects.requireNonNull(glosa);
        this.estado = Objects.requireNonNull(estado);
        this.ejecutadoEn = Objects.requireNonNull(ejecutadoEn);
        this.saldoOrigenPosterior = Objects.requireNonNull(saldoOrigenPosterior);
    }

    public String getIdTransferencia() {
        return idTransferencia;
    }

    public String getNumeroComprobante() {
        return numeroComprobante;
    }

    public String getIdPrecalculo() {
        return idPrecalculo;
    }

    public String getClaveIdempotencia() {
        return claveIdempotencia;
    }

    public String getIdUsuarioSolicitante() {
        return idUsuarioSolicitante;
    }

    public String getCuentaOrigen() {
        return cuentaOrigen;
    }

    public String getCuentaDestino() {
        return cuentaDestino;
    }

    public String getNombreTitularDestino() {
        return nombreTitularDestino;
    }

    public Dinero getMonto() {
        return monto;
    }

    public Dinero getComision() {
        return comision;
    }

    public Dinero getTotalDebitar() {
        return totalDebitar;
    }

    public ConversionMoneda getConversion() {
        return conversion;
    }

    public BigDecimal getTipoCambio() {
        return conversion.tipoCambio();
    }

    public Dinero getMontoAcreditar() {
        return conversion.montoAcreditar();
    }

    public Moneda getMonedaDestino() {
        return conversion.monedaDestino();
    }

    public String getGlosa() {
        return glosa;
    }

    public EstadoTransferencia getEstado() {
        return estado;
    }

    public Instant getEjecutadoEn() {
        return ejecutadoEn;
    }

    public Dinero getSaldoOrigenPosterior() {
        return saldoOrigenPosterior;
    }

    public boolean perteneceA(String idUsuario) {
        return idUsuarioSolicitante.equals(idUsuario);
    }
}

