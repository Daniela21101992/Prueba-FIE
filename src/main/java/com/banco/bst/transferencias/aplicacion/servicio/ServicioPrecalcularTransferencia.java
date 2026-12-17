package com.banco.bst.transferencias.aplicacion.servicio;

import com.banco.bst.transferencias.aplicacion.dto.ComandoPrecalcularTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoPrecalculoTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoPrecalcularTransferencia;
import com.banco.bst.transferencias.dominio.excepcion.RecursoNoEncontradoExcepcion;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.EstadoPrecalculo;
import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioPrecalculo;
import com.banco.bst.transferencias.dominio.servicio.ServicioDominioTransferencia;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Servicio de aplicación que orquesta el caso de uso de precálculo de transferencia interna.
 */
public class ServicioPrecalcularTransferencia implements CasoUsoPrecalcularTransferencia {

    private final RepositorioCuenta repositorioCuenta;
    private final RepositorioPrecalculo repositorioPrecalculo;
    private final ServicioDominioTransferencia servicioDominio;
    private final Clock reloj;
    private final Duration vigenciaPrecalculo;

    public ServicioPrecalcularTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioPrecalculo repositorioPrecalculo,
            ServicioDominioTransferencia servicioDominio,
            Clock reloj,
            Duration vigenciaPrecalculo
    ) {
        this.repositorioCuenta = repositorioCuenta;
        this.repositorioPrecalculo = repositorioPrecalculo;
        this.servicioDominio = servicioDominio;
        this.reloj = reloj;
        this.vigenciaPrecalculo = vigenciaPrecalculo;
    }

    @Override
    public ResultadoPrecalculoTransferencia precalcular(ComandoPrecalcularTransferencia comando) {
        Cuenta cuentaOrigen = repositorioCuenta.buscarPorNumeroCuenta(comando.cuentaOrigen())
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "CUENTA_ORIGEN_NO_ENCONTRADA",
                        "No se encontró la cuenta de origen: " + comando.cuentaOrigen()
                ));

        Cuenta cuentaDestino = repositorioCuenta.buscarPorNumeroCuenta(comando.cuentaDestino())
                .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                        "CUENTA_DESTINO_NO_ENCONTRADA",
                        "No se encontró la cuenta de destino: " + comando.cuentaDestino()
                ));

        Dinero montoTransferencia = Dinero.de(comando.monto(), comando.moneda());
        Instant ahora = Instant.now(reloj);
        LocalDate fechaOperativa = LocalDate.ofInstant(ahora, reloj.getZone());

        Dinero comision = servicioDominio.validarYCalcularComision(
                comando.idUsuarioAutenticado(),
                cuentaOrigen,
                cuentaDestino,
                montoTransferencia,
                fechaOperativa
        );

        Dinero totalDebitar = montoTransferencia.sumar(comision);
        Dinero saldoProyectadoDespues = cuentaOrigen.getSaldo().restar(totalDebitar);

        PrecalculoTransferencia precalculo = new PrecalculoTransferencia(
                UUID.randomUUID().toString(),
                comando.idUsuarioAutenticado(),
                cuentaOrigen.getNumeroCuenta(),
                cuentaDestino.getNumeroCuenta(),
                cuentaDestino.getNombreTitular(),
                montoTransferencia,
                comision,
                totalDebitar,
                comando.glosa().trim(),
                ahora,
                ahora.plus(vigenciaPrecalculo),
                EstadoPrecalculo.PENDIENTE
        );

        repositorioPrecalculo.guardar(precalculo);

        return new ResultadoPrecalculoTransferencia(
                precalculo.getIdPrecalculo(),
                precalculo.getCuentaOrigen(),
                precalculo.getCuentaDestino(),
                precalculo.getNombreTitularDestino(),
                precalculo.getMonto().getMonto(),
                precalculo.getComision().getMonto(),
                precalculo.getTotalDebitar().getMonto(),
                precalculo.getMonto().getMoneda(),
                precalculo.getGlosa(),
                cuentaOrigen.getSaldo().getMonto(),
                saldoProyectadoDespues.getMonto(),
                precalculo.getCreadoEn(),
                precalculo.getExpiraEn(),
                precalculo.getEstado()
        );
    }
}

