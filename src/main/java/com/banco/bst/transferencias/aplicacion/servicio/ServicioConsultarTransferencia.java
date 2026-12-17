package com.banco.bst.transferencias.aplicacion.servicio;

import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResumenCuenta;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConsultarTransferencia;
import com.banco.bst.transferencias.dominio.excepcion.AutorizacionDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.RecursoNoEncontradoExcepcion;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Transferencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioTransferencia;

import java.util.Comparator;
import java.util.List;

/**
 * Servicio de aplicación para consultar cuentas del cliente autenticado y comprobantes de transferencias.
 */
public class ServicioConsultarTransferencia implements CasoUsoConsultarTransferencia {

    private final RepositorioCuenta repositorioCuenta;
    private final RepositorioTransferencia repositorioTransferencia;

    public ServicioConsultarTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioTransferencia repositorioTransferencia
    ) {
        this.repositorioCuenta = repositorioCuenta;
        this.repositorioTransferencia = repositorioTransferencia;
    }

    @Override
    public List<ResumenCuenta> listarCuentasPropias(String idUsuarioAutenticado) {
        return repositorioCuenta.buscarPorIdTitular(idUsuarioAutenticado).stream()
                .sorted(Comparator.comparing(Cuenta::getNumeroCuenta))
                .map(cuenta -> new ResumenCuenta(
                        cuenta.getNumeroCuenta(),
                        cuenta.getIdTitular(),
                        cuenta.getNombreTitular(),
                        cuenta.getMoneda(),
                        cuenta.getSaldo().getMonto(),
                        cuenta.getEstado()
                ))
                .toList();
    }

    @Override
    public ResultadoConfirmacionTransferencia obtenerTransferenciaPorId(
            String idTransferencia,
            String idUsuarioAutenticado
    ) {
        Transferencia transferencia = repositorioTransferencia.buscarPorId(idTransferencia)
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "TRANSFERENCIA_NO_ENCONTRADA",
                        "No se encontró la transferencia solicitada: " + idTransferencia
                ));

        if (!transferencia.perteneceA(idUsuarioAutenticado)) {
            throw new AutorizacionDominioExcepcion(
                    "TRANSFERENCIA_NO_PERTENECE_AL_CLIENTE",
                    "No tiene permisos para consultar esta transferencia."
            );
        }

        return new ResultadoConfirmacionTransferencia(
                transferencia.getIdTransferencia(),
                transferencia.getNumeroComprobante(),
                transferencia.getIdPrecalculo(),
                transferencia.getEstado(),
                transferencia.getCuentaOrigen(),
                transferencia.getCuentaDestino(),
                transferencia.getNombreTitularDestino(),
                transferencia.getMonto().getMonto(),
                transferencia.getComision().getMonto(),
                transferencia.getTotalDebitar().getMonto(),
                transferencia.getMonto().getMoneda(),
                transferencia.getGlosa(),
                transferencia.getEjecutadoEn(),
                transferencia.getSaldoOrigenPosterior().getMonto(),
                false
        );
    }
}

