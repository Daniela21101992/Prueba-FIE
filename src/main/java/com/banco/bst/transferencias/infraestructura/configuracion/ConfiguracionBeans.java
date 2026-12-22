package com.banco.bst.transferencias.infraestructura.configuracion;

import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConsultarTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoPrecalcularTransferencia;
import com.banco.bst.transferencias.aplicacion.servicio.ServicioConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.servicio.ServicioConsultarTransferencia;
import com.banco.bst.transferencias.aplicacion.servicio.ServicioPrecalcularTransferencia;
import com.banco.bst.transferencias.dominio.puerto.PuertoCoreBst;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioIdempotencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioPrecalculo;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioTransferencia;
import com.banco.bst.transferencias.dominio.servicio.ServicioDominioTransferencia;
import com.banco.bst.transferencias.dominio.servicio.ServicioTipoCambio;
import com.banco.bst.transferencias.dominio.validador.ValidadorTransferencia;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;

/**
 * Ensamblado de dependencias (Composition Root) en la capa de infraestructura.
 * Mantiene las capas de dominio y aplicación 100% libres de anotaciones de Spring.
 */
@Configuration
public class ConfiguracionBeans {

    @Bean
    public Clock relojSistema() {
        return Clock.systemUTC();
    }

    @Bean
    public ValidadorTransferencia validadorTransferencia() {
        return new ValidadorTransferencia();
    }

    @Bean
    public ServicioTipoCambio servicioTipoCambio(
            @Value("${bst.transferencias.tipo-cambio.compra-usd-bob:6.86}") BigDecimal compraUsdBob,
            @Value("${bst.transferencias.tipo-cambio.venta-bob-usd:6.96}") BigDecimal ventaBobUsd
    ) {
        return new ServicioTipoCambio(compraUsdBob, ventaBobUsd);
    }

    @Bean
    public ServicioDominioTransferencia servicioDominioTransferencia(
            ValidadorTransferencia validadorTransferencia,
            ServicioTipoCambio servicioTipoCambio
    ) {
        return new ServicioDominioTransferencia(validadorTransferencia, servicioTipoCambio);
    }

    @Bean
    public CasoUsoPrecalcularTransferencia casoUsoPrecalcularTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioPrecalculo repositorioPrecalculo,
            ServicioDominioTransferencia servicioDominio,
            Clock relojSistema,
            @Value("${bst.transferencias.vigencia-precalculo-minutos:5}") long vigenciaMinutos
    ) {
        return new ServicioPrecalcularTransferencia(
                repositorioCuenta,
                repositorioPrecalculo,
                servicioDominio,
                relojSistema,
                Duration.ofMinutes(vigenciaMinutos)
        );
    }

    @Bean
    public CasoUsoConfirmarTransferencia casoUsoConfirmarTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioPrecalculo repositorioPrecalculo,
            RepositorioTransferencia repositorioTransferencia,
            RepositorioIdempotencia repositorioIdempotencia,
            ServicioDominioTransferencia servicioDominio,
            PuertoCoreBst puertoCoreBst,
            Clock relojSistema,
            @Value("${bst.transferencias.otp-valido-demo:123456}") String otpValidoDemo,
            @Value("${bst.transferencias.vigencia-idempotencia-horas:24}") long vigenciaIdempotenciaHoras
    ) {
        return new ServicioConfirmarTransferencia(
                repositorioCuenta,
                repositorioPrecalculo,
                repositorioTransferencia,
                repositorioIdempotencia,
                servicioDominio,
                puertoCoreBst,
                relojSistema,
                otpValidoDemo,
                Duration.ofHours(vigenciaIdempotenciaHoras)
        );
    }

    @Bean
    public CasoUsoConsultarTransferencia casoUsoConsultarTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioTransferencia repositorioTransferencia
    ) {
        return new ServicioConsultarTransferencia(repositorioCuenta, repositorioTransferencia);
    }
}
