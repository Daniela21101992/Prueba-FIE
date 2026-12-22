package com.banco.bst.transferencias.dominio.modelo;

import java.time.Instant;
import java.util.Objects;

/**
 * Registro inmutable que controla el estado y vigencia (TTL) de una clave de idempotencia por usuario.
 */
public record RegistroIdempotencia(
        String claveIdempotencia,
        String idUsuario,
        String idPrecalculo,
        EstadoIdempotencia estado,
        String idTransferencia,
        Instant creadoEn,
        Instant expiraEn
) {

    public RegistroIdempotencia {
        Objects.requireNonNull(claveIdempotencia, "La clave de idempotencia es obligatoria");
        Objects.requireNonNull(idUsuario, "El usuario es obligatorio");
        Objects.requireNonNull(idPrecalculo, "El idPrecalculo es obligatorio");
        Objects.requireNonNull(estado, "El estado es obligatorio");
        Objects.requireNonNull(creadoEn, "La fecha de creación es obligatoria");
        Objects.requireNonNull(expiraEn, "La fecha de expiración es obligatoria");
    }

    public static RegistroIdempotencia iniciar(
            String claveIdempotencia,
            String idUsuario,
            String idPrecalculo,
            Instant ahora,
            Instant expiraEn
    ) {
        return new RegistroIdempotencia(
                claveIdempotencia,
                idUsuario,
                idPrecalculo,
                EstadoIdempotencia.EN_PROCESO,
                null,
                ahora,
                expiraEn
        );
    }

    public RegistroIdempotencia completar(String idTransferenciaCompletada) {
        return new RegistroIdempotencia(
                claveIdempotencia,
                idUsuario,
                idPrecalculo,
                EstadoIdempotencia.COMPLETADA,
                Objects.requireNonNull(idTransferenciaCompletada, "El idTransferencia es obligatorio"),
                creadoEn,
                expiraEn
        );
    }

    public boolean estaExpirado(Instant ahora) {
        return ahora.isAfter(expiraEn);
    }

    public boolean estaEnProceso() {
        return estado == EstadoIdempotencia.EN_PROCESO;
    }

    public boolean estaCompletado() {
        return estado == EstadoIdempotencia.COMPLETADA;
    }

    public boolean correspondeAPrecalculo(String idPrecalculoSolicitado) {
        return idPrecalculo.equals(idPrecalculoSolicitado);
    }
}

