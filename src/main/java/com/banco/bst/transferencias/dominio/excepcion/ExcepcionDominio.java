package com.banco.bst.transferencias.dominio.excepcion;

/**
 * Excepción base del dominio con código de error de negocio estandarizado.
 */
public abstract class ExcepcionDominio extends RuntimeException {

    private final String codigoError;

    protected ExcepcionDominio(String codigoError, String mensaje) {
        super(mensaje);
        this.codigoError = codigoError;
    }

    public String getCodigoError() {
        return codigoError;
    }
}

