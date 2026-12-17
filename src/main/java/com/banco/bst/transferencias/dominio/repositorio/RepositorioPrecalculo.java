package com.banco.bst.transferencias.dominio.repositorio;

import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;

import java.util.Optional;

/**
 * Puerto de persistencia para precálculos (cotizaciones temporales) de transferencias.
 */
public interface RepositorioPrecalculo {

    PrecalculoTransferencia guardar(PrecalculoTransferencia precalculo);

    Optional<PrecalculoTransferencia> buscarPorId(String idPrecalculo);
}

