package com.banco.bst.transferencias.aplicacion.puerto;

import com.banco.bst.transferencias.aplicacion.dto.ComandoPrecalcularTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoPrecalculoTransferencia;

/**
 * Puerto de entrada (Caso de Uso) para el precálculo de transferencias internas.
 */
public interface CasoUsoPrecalcularTransferencia {

    ResultadoPrecalculoTransferencia precalcular(ComandoPrecalcularTransferencia comando);
}

