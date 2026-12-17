package com.banco.bst.transferencias.dominio.repositorio;

import com.banco.bst.transferencias.dominio.modelo.Transferencia;

import java.util.Optional;

/**
 * Puerto de persistencia para transferencias confirmadas y control de idempotencia.
 */
public interface RepositorioTransferencia {

    Transferencia guardar(Transferencia transferencia);

    Optional<Transferencia> buscarPorId(String idTransferencia);

    Optional<Transferencia> buscarPorClaveIdempotenciaYUsuario(String claveIdempotencia, String idUsuario);
}

