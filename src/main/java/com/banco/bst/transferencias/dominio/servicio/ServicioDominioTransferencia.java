package com.banco.bst.transferencias.dominio.servicio;

import com.banco.bst.transferencias.dominio.modelo.ConversionMoneda;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import com.banco.bst.transferencias.dominio.validador.ValidadorTransferencia;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Servicio de dominio puro que coordina las validaciones de negocio y el cálculo de comisiones
 * para transferencias internas en BST. No depende de Spring ni de infraestructura.
 */
public class ServicioDominioTransferencia {

    private static final BigDecimal UMBRAL_COMISION_TERCEROS_BOB = new BigDecimal("5000.00");
    private static final BigDecimal UMBRAL_COMISION_TERCEROS_USD = new BigDecimal("700.00");

    private static final BigDecimal COMISION_FIJA_TERCEROS_BOB = new BigDecimal("5.00");
    private static final BigDecimal COMISION_FIJA_TERCEROS_USD = new BigDecimal("1.00");

    private final ValidadorTransferencia validador;
    private final ServicioTipoCambio servicioTipoCambio;

    public ServicioDominioTransferencia() {
        this(new ValidadorTransferencia(), new ServicioTipoCambio());
    }

    public ServicioDominioTransferencia(ValidadorTransferencia validador) {
        this(validador, new ServicioTipoCambio());
    }

    public ServicioDominioTransferencia(ValidadorTransferencia validador, ServicioTipoCambio servicioTipoCambio) {
        this.validador = validador;
        this.servicioTipoCambio = servicioTipoCambio;
    }

    public ConversionMoneda calcularConversion(Dinero montoOrigen, Moneda monedaDestino) {
        return servicioTipoCambio.convertir(montoOrigen, monedaDestino);
    }

    /**
     * Valida todas las reglas de negocio previas a la transferencia y retorna la comisión aplicable.
     */
    public Dinero validarYCalcularComision(
            String idUsuarioAutenticado,
            Cuenta cuentaOrigen,
            Cuenta cuentaDestino,
            Dinero montoTransferencia,
            LocalDate fechaOperativa
    ) {
        validador.validarTitularidad(idUsuarioAutenticado, cuentaOrigen);
        validador.validarCuentasYMoneda(cuentaOrigen, cuentaDestino, montoTransferencia);
        validador.validarLimitesOperativos(cuentaOrigen, montoTransferencia, fechaOperativa);

        Dinero comision = calcularComision(cuentaOrigen, cuentaDestino, montoTransferencia);
        Dinero totalDebitar = montoTransferencia.sumar(comision);

        validador.validarSaldoDisponible(cuentaOrigen, totalDebitar);

        return comision;
    }

    public Dinero calcularComision(Cuenta cuentaOrigen, Cuenta cuentaDestino, Dinero monto) {
        // Las transferencias entre cuentas propias del mismo titular son sin costo.
        if (cuentaOrigen.getIdTitular().equals(cuentaDestino.getIdTitular())) {
            return Dinero.cero(monto.getMoneda());
        }

        Moneda moneda = monto.getMoneda();
        Dinero umbral = moneda == Moneda.BOB
                ? Dinero.de(UMBRAL_COMISION_TERCEROS_BOB, Moneda.BOB)
                : Dinero.de(UMBRAL_COMISION_TERCEROS_USD, Moneda.USD);

        if (monto.esMayorQue(umbral)) {
            return moneda == Moneda.BOB
                    ? Dinero.de(COMISION_FIJA_TERCEROS_BOB, Moneda.BOB)
                    : Dinero.de(COMISION_FIJA_TERCEROS_USD, Moneda.USD);
        }

        return Dinero.cero(moneda);
    }
}
