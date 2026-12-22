package com.banco.bst.transferencias.dominio.repositorio;

import com.banco.bst.transferencias.dominio.modelo.RegistroIdempotencia;

import java.time.Instant;
import java.util.Optional;

/**
 * Puerto de persistencia para controlar el ciclo de vida (EN_PROCESO / COMPLETADA) y TTL
 * de las claves de idempotencia de forma atómica.
 * En producción se respalda con BD relacional (UNIQUE INDEX) o Redis (SET NX EX).
 */
public interface RepositorioIdempotencia {

    /**
     * Intenta reservar atómicamente la clave en estado EN_PROCESO.
     *
     * @return Optional.empty() si la reserva tuvo éxito; o el registro activo existente si ya estaba registrada.
     */
    Optional<RegistroIdempotencia> intentarReservar(RegistroIdempotencia nuevoRegistro, Instant ahora);

    /**
     * Marca una reserva EN_PROCESO como COMPLETADA asociando el identificador de la transferencia ejecutada.
     */
    void marcarCompletado(String claveIdempotencia, String idUsuario, String idTransferencia);

    /**
     * Libera una reserva EN_PROCESO tras un error transitorio o de validación para permitir reintento seguro.
     */
    void liberarReserva(String claveIdempotencia, String idUsuario);
}

