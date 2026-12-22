package com.banco.bst.transferencias.dominio.modelo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Entidad que representa un precálculo (cotización temporal) previo a la confirmación de la transferencia.
 */
public class PrecalculoTransferencia {

    private final String idPrecalculo;
    private final String idUsuarioSolicitante;
    private final String cuentaOrigen;
    private final String cuentaDestino;
    private final String nombreTitularDestino;
    private final Dinero monto;
    private final Dinero comision;
    private final Dinero totalDebitar;
    private final ConversionMoneda conversion;
    private final String glosa;
    private final Instant creadoEn;
    private final Instant expiraEn;
    private EstadoPrecalculo estado;

    public PrecalculoTransferencia(
            String idPrecalculo,
            String idUsuarioSolicitante,
            String cuentaOrigen,
            String cuentaDestino,
            String nombreTitularDestino,
            Dinero monto,
            Dinero comision,
            Dinero totalDebitar,
            String glosa,
            Instant creadoEn,
            Instant expiraEn,
            EstadoPrecalculo estado
    ) {
        this(
                idPrecalculo,
                idUsuarioSolicitante,
                cuentaOrigen,
                cuentaDestino,
                nombreTitularDestino,
                monto,
                comision,
                totalDebitar,
                ConversionMoneda.sinConversion(monto),
                glosa,
                creadoEn,
                expiraEn,
                estado
        );
    }

    public PrecalculoTransferencia(
            String idPrecalculo,
            String idUsuarioSolicitante,
            String cuentaOrigen,
            String cuentaDestino,
            String nombreTitularDestino,
            Dinero monto,
            Dinero comision,
            Dinero totalDebitar,
            ConversionMoneda conversion,
            String glosa,
            Instant creadoEn,
            Instant expiraEn,
            EstadoPrecalculo estado
    ) {
        this.idPrecalculo = Objects.requireNonNull(idPrecalculo);
        this.idUsuarioSolicitante = Objects.requireNonNull(idUsuarioSolicitante);
        this.cuentaOrigen = Objects.requireNonNull(cuentaOrigen);
        this.cuentaDestino = Objects.requireNonNull(cuentaDestino);
        this.nombreTitularDestino = Objects.requireNonNull(nombreTitularDestino);
        this.monto = Objects.requireNonNull(monto);
        this.comision = Objects.requireNonNull(comision);
        this.totalDebitar = Objects.requireNonNull(totalDebitar);
        this.conversion = Objects.requireNonNull(conversion);
        this.glosa = Objects.requireNonNull(glosa);
        this.creadoEn = Objects.requireNonNull(creadoEn);
        this.expiraEn = Objects.requireNonNull(expiraEn);
        this.estado = Objects.requireNonNull(estado);
    }

    public String getIdPrecalculo() {
        return idPrecalculo;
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

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }

    public EstadoPrecalculo getEstado() {
        return estado;
    }

    public boolean perteneceA(String idUsuario) {
        return idUsuarioSolicitante.equals(idUsuario);
    }

    public boolean estaExpirado(Instant ahora) {
        return ahora.isAfter(expiraEn);
    }

    public boolean estaConfirmado() {
        return estado == EstadoPrecalculo.CONFIRMADO;
    }

    public void marcarConfirmado() {
        this.estado = EstadoPrecalculo.CONFIRMADO;
    }

    public void marcarExpirado() {
        this.estado = EstadoPrecalculo.EXPIRADO;
    }
}

