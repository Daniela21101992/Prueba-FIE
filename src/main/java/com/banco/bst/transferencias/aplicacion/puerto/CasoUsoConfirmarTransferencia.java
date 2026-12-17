package com.banco.bst.transferencias.aplicacion.puerto;

import com.banco.bst.transferencias.aplicacion.dto.ComandoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;

/**
 * Puerto de entrada (Caso de Uso) para confirmar y ejecutar una transferencia interna precalculada.
 */
public interface CasoUsoConfirmarTransferencia {

    ResultadoConfirmacionTransferencia confirmar(ComandoConfirmarTransferencia comando);
}

