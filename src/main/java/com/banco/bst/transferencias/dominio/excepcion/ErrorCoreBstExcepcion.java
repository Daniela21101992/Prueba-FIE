package com.banco.bst.transferencias.dominio.excepcion;

/**
 * Excepción de dominio para errores técnicos inesperados devueltos por el Core BST (HTTP 500).
 */
public class ErrorCoreBstExcepcion extends ExcepcionDominio {

    public ErrorCoreBstExcepcion(String codigoError, String mensaje) {
        super(codigoError, mensaje);
    }
}

