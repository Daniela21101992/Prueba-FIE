package com.banco.bst.transferencias.dominio.validador;

import com.banco.bst.transferencias.dominio.excepcion.AutorizacionDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ConflictoDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ReglaNegocioExcepcion;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.Moneda;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Validador de reglas de dominio para transferencias internas en BST.
 * Centraliza validaciones de titularidad, cuentas activas, moneda compatible, límites y saldo disponible.
 */
public class ValidadorTransferencia {

    private static final BigDecimal MONTO_MINIMO_BOB = new BigDecimal("1.00");
    private static final BigDecimal MONTO_MINIMO_USD = new BigDecimal("1.00");

    private static final BigDecimal LIMITE_POR_OPERACION_BOB = new BigDecimal("50000.00");
    private static final BigDecimal LIMITE_POR_OPERACION_USD = new BigDecimal("7000.00");

    private static final BigDecimal LIMITE_DIARIO_BOB = new BigDecimal("100000.00");
    private static final BigDecimal LIMITE_DIARIO_USD = new BigDecimal("14000.00");

    public void validarTitularidad(String idUsuarioAutenticado, Cuenta cuentaOrigen) {
        if (!cuentaOrigen.perteneceA(idUsuarioAutenticado)) {
            throw new AutorizacionDominioExcepcion(
                    "CUENTA_NO_PERTENECE_AL_CLIENTE",
                    "La cuenta de origen no pertenece al cliente autenticado."
            );
        }
    }

    public void validarCuentasYMoneda(Cuenta cuentaOrigen, Cuenta cuentaDestino, Dinero montoTransferencia) {
        if (cuentaOrigen.getNumeroCuenta().equals(cuentaDestino.getNumeroCuenta())) {
            throw new ReglaNegocioExcepcion(
                    "TRANSFERENCIA_MISMA_CUENTA",
                    "La cuenta de origen y la cuenta de destino no pueden ser la misma."
            );
        }

        if (!cuentaOrigen.estaActiva()) {
            throw new ReglaNegocioExcepcion(
                    "CUENTA_ORIGEN_INACTIVA",
                    "La cuenta de origen no se encuentra activa (estado actual: " + cuentaOrigen.getEstado() + ")."
            );
        }

        if (!cuentaDestino.estaActiva()) {
            throw new ReglaNegocioExcepcion(
                    "CUENTA_DESTINO_INACTIVA",
                    "La cuenta de destino no se encuentra activa (estado actual: " + cuentaDestino.getEstado() + ")."
            );
        }

        if (cuentaOrigen.getMoneda() != montoTransferencia.getMoneda()
                || cuentaDestino.getMoneda() != montoTransferencia.getMoneda()) {
            throw new ReglaNegocioExcepcion(
                    "MONEDA_INCOMPATIBLE",
                    "La moneda solicitada debe coincidir con la cuenta de origen y la cuenta de destino."
            );
        }
    }

    public void validarLimitesOperativos(Cuenta cuentaOrigen, Dinero montoTransferencia, LocalDate fechaOperativa) {
        Moneda moneda = montoTransferencia.getMoneda();
        Dinero montoMinimo = moneda == Moneda.BOB
                ? Dinero.de(MONTO_MINIMO_BOB, Moneda.BOB)
                : Dinero.de(MONTO_MINIMO_USD, Moneda.USD);

        if (montoTransferencia.esMenorQue(montoMinimo)) {
            throw new ReglaNegocioExcepcion(
                    "MONTO_MENOR_AL_MINIMO",
                    "El monto mínimo por transferencia es " + montoMinimo + "."
            );
        }

        Dinero maximoPorOperacion = moneda == Moneda.BOB
                ? Dinero.de(LIMITE_POR_OPERACION_BOB, Moneda.BOB)
                : Dinero.de(LIMITE_POR_OPERACION_USD, Moneda.USD);

        if (montoTransferencia.esMayorQue(maximoPorOperacion)) {
            throw new ReglaNegocioExcepcion(
                    "MONTO_SUPERA_LIMITE_OPERACION",
                    "El monto supera el límite máximo permitido por operación (" + maximoPorOperacion + ")."
            );
        }

        Dinero limiteDiario = moneda == Moneda.BOB
                ? Dinero.de(LIMITE_DIARIO_BOB, Moneda.BOB)
                : Dinero.de(LIMITE_DIARIO_USD, Moneda.USD);

        Dinero acumuladoHoy = cuentaOrigen.obtenerAcumuladoDiario(fechaOperativa);
        Dinero proyectadoDiario = acumuladoHoy.sumar(montoTransferencia);

        if (proyectadoDiario.esMayorQue(limiteDiario)) {
            throw new ReglaNegocioExcepcion(
                    "LIMITE_DIARIO_EXCEDIDO",
                    "La operación supera el límite diario acumulado (" + limiteDiario + "). Acumulado hoy: " + acumuladoHoy + "."
            );
        }
    }

    public void validarSaldoDisponible(Cuenta cuentaOrigen, Dinero totalDebitar) {
        if (!cuentaOrigen.tieneSaldoSuficiente(totalDebitar)) {
            // Mapea a HTTP 409 Conflict según el contrato de API definido para saldo insuficiente.
            throw new ConflictoDominioExcepcion(
                    "SALDO_INSUFICIENTE",
                    "Saldo insuficiente en la cuenta de origen. Total requerido (monto + comisión): " + totalDebitar + "."
            );
        }
    }
}

