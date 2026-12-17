package com.banco.bst.transferencias.dominio.excepcion;

/**
 * Excepción de dominio para timeout o indisponibilidad del Core BST (HTTP 504 Gateway Timeout).
 */
public class TimeoutCoreBstExcepcion extends ExcepcionDominio {

    public TimeoutCoreBstExcepcion(String codigoError, String mensaje) {
        super(codigoError, mensaje);
    }
}

