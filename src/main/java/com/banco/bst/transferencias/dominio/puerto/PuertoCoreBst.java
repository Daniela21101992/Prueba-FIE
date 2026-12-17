package com.banco.bst.transferencias.dominio.puerto;

import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;

/**
 * Puerto de salida hacia el Core Bancario BST para ejecutar la transacción síncrona atómica.
 * Permite simular fallos controlados (ej. monto 9999 -> timeout 504) y facilitar mocks con Mockito.
 */
public interface PuertoCoreBst {

    /**
     * Solicita al Core BST la ejecución atómica de la transferencia y retorna el código de autorización del core.
     */
    String ejecutarTransferenciaEnCore(PrecalculoTransferencia precalculo, String claveIdempotencia);
}

