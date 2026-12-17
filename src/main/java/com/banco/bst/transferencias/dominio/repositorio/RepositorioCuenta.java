package com.banco.bst.transferencias.dominio.repositorio;

import com.banco.bst.transferencias.dominio.modelo.Cuenta;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de persistencia de cuentas definido en el dominio (inversión de dependencias).
 */
public interface RepositorioCuenta {

    Optional<Cuenta> buscarPorNumeroCuenta(String numeroCuenta);

    List<Cuenta> buscarPorIdTitular(String idTitular);

    void guardar(Cuenta cuenta);
}

