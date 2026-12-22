package com.banco.bst.transferencias.aplicacion.servicio;

import com.banco.bst.transferencias.aplicacion.dto.ComandoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ComandoPrecalcularTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoPrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.excepcion.AutorizacionDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ConflictoDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ReglaNegocioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.TimeoutCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.modelo.EstadoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import com.banco.bst.transferencias.dominio.modelo.RegistroIdempotencia;
import com.banco.bst.transferencias.dominio.servicio.ServicioDominioTransferencia;
import com.banco.bst.transferencias.infraestructura.integracion.ClienteCoreBstSimulado;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioCuentaEnMemoria;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioIdempotenciaEnMemoria;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioPrecalculoEnMemoria;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioTransferenciaEnMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicioConfirmarTransferenciaTest {

    private RepositorioCuentaEnMemoria repositorioCuenta;
    private RepositorioPrecalculoEnMemoria repositorioPrecalculo;
    private RepositorioTransferenciaEnMemoria repositorioTransferencia;
    private RepositorioIdempotenciaEnMemoria repositorioIdempotencia;
    private ServicioDominioTransferencia servicioDominio;
    private ClienteCoreBstSimulado clienteCoreBst;
    private Instant fechaFija;

    @BeforeEach
    void inicializar() {
        repositorioCuenta = new RepositorioCuentaEnMemoria();
        repositorioPrecalculo = new RepositorioPrecalculoEnMemoria();
        repositorioTransferencia = new RepositorioTransferenciaEnMemoria();
        repositorioIdempotencia = new RepositorioIdempotenciaEnMemoria();
        servicioDominio = new ServicioDominioTransferencia();
        clienteCoreBst = new ClienteCoreBstSimulado();
        fechaFija = Instant.parse("2026-12-17T15:00:00Z");
    }

    @Test
    @DisplayName("Debe confirmar transferencia, actualizar saldos y responder de forma idempotente ante reintento")
    void debeConfirmarTransferenciaYManejarReintentoIdempotente() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, servicioDominio,
                clienteCoreBst, reloj, "123456"
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001",
                        "1001-0001-0001",
                        "1001-0002-0001",
                        new BigDecimal("6000.00"),
                        Moneda.BOB,
                        "Pago proveedor"
                )
        );

        assertThat(precalculo.comision()).isEqualByComparingTo("5.00");
        assertThat(precalculo.totalDebitar()).isEqualByComparingTo("6005.00");

        ResultadoConfirmacionTransferencia primeraConfirmacion = servicioConfirmacion.confirmar(
                new ComandoConfirmarTransferencia(
                        "CLI-001",
                        precalculo.idPrecalculo(),
                        "123456",
                        "clave-idem-001"
                )
        );

        assertThat(primeraConfirmacion.estado()).isEqualTo(EstadoTransferencia.COMPLETADA);
        assertThat(primeraConfirmacion.reintentoIdempotente()).isFalse();
        assertThat(primeraConfirmacion.saldoOrigenPosterior()).isEqualByComparingTo("18995.00");
        assertThat(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001").orElseThrow().getSaldo().getMonto())
                .isEqualByComparingTo("18000.00");

        // Reintento con misma clave de idempotencia y mismo idPrecalculo -> no debe volver a debitar
        ResultadoConfirmacionTransferencia reintento = servicioConfirmacion.confirmar(
                new ComandoConfirmarTransferencia(
                        "CLI-001",
                        precalculo.idPrecalculo(),
                        "123456",
                        "clave-idem-001"
                )
        );

        assertThat(reintento.reintentoIdempotente()).isTrue();
        assertThat(reintento.idTransferencia()).isEqualTo(primeraConfirmacion.idTransferencia());
        assertThat(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001").orElseThrow().getSaldo().getMonto())
                .isEqualByComparingTo("18995.00");
    }

    @Test
    @DisplayName("Simulación de fallo controlado: monto 9999.00 provoca TimeoutCoreBstExcepcion sin alterar saldos")
    void debeSimularTimeoutCoreBstParaMonto9999SinDebitar() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, servicioDominio,
                clienteCoreBst, reloj, "123456"
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001",
                        "1001-0001-0001",
                        "1001-0002-0001",
                        new BigDecimal("9999.00"),
                        Moneda.BOB,
                        "Prueba timeout controlado"
                )
        );

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001",
                precalculo.idPrecalculo(),
                "123456",
                "clave-idem-9999"
        )))
                .isInstanceOf(TimeoutCoreBstExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("TIMEOUT_CORE_BST");

        // Verificar que los saldos quedaron intactos tras el fallo del Core BST
        assertThat(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001").orElseThrow().getSaldo().getMonto())
                .isEqualByComparingTo("25000.00");
        assertThat(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001").orElseThrow().getSaldo().getMonto())
                .isEqualByComparingTo("12000.00");
    }

    @Test
    @DisplayName("Debe rechazar confirmación cuando el precálculo ha expirado")
    void debeRechazarPrecalculoExpirado() {
        Clock relojPrecalculo = Clock.fixed(fechaFija, ZoneOffset.UTC);
        Clock relojExpirado = Clock.fixed(fechaFija.plus(Duration.ofMinutes(6)), ZoneOffset.UTC);

        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, relojPrecalculo, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, servicioDominio,
                clienteCoreBst, relojExpirado, "123456"
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001",
                        "1001-0001-0001",
                        "1001-0002-0001",
                        new BigDecimal("1000.00"),
                        Moneda.BOB,
                        "Pago servicios"
                )
        );

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001",
                precalculo.idPrecalculo(),
                "123456",
                "clave-idem-exp"
        )))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("PRECALCULO_EXPIRADO");
    }

    @Test
    @DisplayName("Debe rechazar confirmación con OTP inválido")
    void debeRechazarOtpInvalido() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, servicioDominio,
                clienteCoreBst, reloj, "123456"
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001",
                        "1001-0001-0001",
                        "1001-0002-0001",
                        new BigDecimal("500.00"),
                        Moneda.BOB,
                        "Prueba OTP"
                )
        );

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001",
                precalculo.idPrecalculo(),
                "999999",
                "clave-idem-otp"
        )))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("OTP_INVALIDO");
    }

    @Test
    @DisplayName("Debe rechazar confirmación si otro usuario intenta usar el idPrecalculo")
    void debeRechazarPrecalculoDeOtroCliente() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, servicioDominio,
                clienteCoreBst, reloj, "123456"
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001",
                        "1001-0001-0001",
                        "1001-0002-0001",
                        new BigDecimal("500.00"),
                        Moneda.BOB,
                        "Transferencia normal"
                )
        );

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-002",
                precalculo.idPrecalculo(),
                "123456",
                "clave-idem-otro-usuario"
        )))
                .isInstanceOf(AutorizacionDominioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("PRECALCULO_NO_PERTENECE_AL_CLIENTE");
    }

    @Test
    @DisplayName("Debe devolver conflicto si se reutiliza una clave de idempotencia con otro idPrecalculo")
    void debeRechazarReusoClaveIdempotenciaConOtroPrecalculo() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, servicioDominio,
                clienteCoreBst, reloj, "123456"
        );

        ResultadoPrecalculoTransferencia precalculo1 = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "1001-0002-0001", new BigDecimal("200.00"), Moneda.BOB, "Pago 1"
                )
        );
        ResultadoPrecalculoTransferencia precalculo2 = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "1001-0002-0001", new BigDecimal("300.00"), Moneda.BOB, "Pago 2"
                )
        );

        servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001", precalculo1.idPrecalculo(), "123456", "misma-clave"
        ));

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001", precalculo2.idPrecalculo(), "123456", "misma-clave"
        )))
                .isInstanceOf(ConflictoDominioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("CONFLICTO_CLAVE_IDEMPOTENCIA");
    }

    @Test
    @DisplayName("Debe bloquear petición concurrente (409 OPERACION_EN_PROCESO) cuando la clave ya está reservada EN_PROCESO")
    void debeBloquearConfirmacionConcurrenteEnProceso() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, repositorioIdempotencia,
                servicioDominio, clienteCoreBst, reloj, "123456", Duration.ofHours(24)
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "1001-0002-0001", new BigDecimal("500.00"), Moneda.BOB, "Pago doble clic"
                )
        );

        // Simulamos que otro hilo acaba de reservar la clave en estado EN_PROCESO
        repositorioIdempotencia.intentarReservar(
                RegistroIdempotencia.iniciar(
                        "clave-en-proceso-01", "CLI-001", precalculo.idPrecalculo(),
                        fechaFija, fechaFija.plus(Duration.ofHours(24))
                ),
                fechaFija
        );

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001", precalculo.idPrecalculo(), "123456", "clave-en-proceso-01"
        )))
                .isInstanceOf(ConflictoDominioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("OPERACION_EN_PROCESO");

        // El saldo no debió alterarse
        assertThat(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001").orElseThrow().getSaldo().getMonto())
                .isEqualByComparingTo("25000.00");
    }

    @Test
    @DisplayName("Debe liberar reserva EN_PROCESO tras error OTP para permitir reintento exitoso con la misma clave")
    void debeLiberarReservaTrasOtpInvalidoYPermitirReintento() {
        Clock reloj = Clock.fixed(fechaFija, ZoneOffset.UTC);
        ServicioPrecalcularTransferencia servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta, repositorioPrecalculo, servicioDominio, reloj, Duration.ofMinutes(5)
        );
        ServicioConfirmarTransferencia servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta, repositorioPrecalculo, repositorioTransferencia, repositorioIdempotencia,
                servicioDominio, clienteCoreBst, reloj, "123456", Duration.ofHours(24)
        );

        ResultadoPrecalculoTransferencia precalculo = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "1001-0002-0001", new BigDecimal("300.00"), Moneda.BOB, "Pago corregido"
                )
        );

        // 1er intento con OTP incorrecto -> falla y libera la reserva
        assertThatThrownBy(() -> servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001", precalculo.idPrecalculo(), "000000", "clave-otp-reintento"
        )))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("OTP_INVALIDO");

        // 2do intento corrigiendo OTP con la MISMA clave -> éxito
        ResultadoConfirmacionTransferencia ok = servicioConfirmacion.confirmar(new ComandoConfirmarTransferencia(
                "CLI-001", precalculo.idPrecalculo(), "123456", "clave-otp-reintento"
        ));

        assertThat(ok.estado()).isEqualTo(EstadoTransferencia.COMPLETADA);
        assertThat(ok.reintentoIdempotente()).isFalse();
        assertThat(ok.saldoOrigenPosterior()).isEqualByComparingTo("24700.00");
    }
}
