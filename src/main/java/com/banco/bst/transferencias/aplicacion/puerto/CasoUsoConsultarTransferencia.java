package com.banco.bst.transferencias.aplicacion.puerto;

import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResumenCuenta;

import java.util.List;

/**
 * Puerto de entrada (Caso de Uso) para consultar cuentas del cliente y comprobantes de transferencias.
 */
public interface CasoUsoConsultarTransferencia {

    List<ResumenCuenta> listarCuentasPropias(String idUsuarioAutenticado);

    ResultadoConfirmacionTransferencia obtenerTransferenciaPorId(String idTransferencia, String idUsuarioAutenticado);
}

