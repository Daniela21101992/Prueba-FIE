package com.banco.bst.transferencias.aplicacion.servicio;

import com.banco.bst.transferencias.aplicacion.dto.ComandoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ComandoPrecalcularTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoPrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.excepcion.ConflictoDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ErrorCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.RecursoNoEncontradoExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.TimeoutCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.EstadoCuenta;
import com.banco.bst.transferencias.dominio.modelo.EstadoPrecalculo;
import com.banco.bst.transferencias.dominio.modelo.EstadoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Transferencia;
import com.banco.bst.transferencias.dominio.puerto.PuertoCoreBst;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioPrecalculo;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioTransferencia;
import com.banco.bst.transferencias.dominio.servicio.ServicioDominioTransferencia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias con JUnit 5 y Mockito para los casos de uso de precálculo y confirmación.
 * Cubre: camino feliz, saldo insuficiente, cuenta inexistente, error interno/timeout de Core BST e idempotencia.
 */
@ExtendWith(MockitoExtension.class)
class ServicioTransferenciaMockitoTest {

    @Mock
    private RepositorioCuenta repositorioCuenta;

    @Mock
    private RepositorioPrecalculo repositorioPrecalculo;

    @Mock
    private RepositorioTransferencia repositorioTransferencia;

    @Mock
    private PuertoCoreBst puertoCoreBst;

    private ServicioPrecalcularTransferencia servicioPrecalculo;
    private ServicioConfirmarTransferencia servicioConfirmacion;
    private Instant instanteFijo;
    private LocalDate fechaFija;

    @BeforeEach
    void inicializar() {
        instanteFijo = Instant.parse("2026-12-17T14:00:00Z");
        fechaFija = LocalDate.of(2026, 12, 17);
        Clock relojFijo = Clock.fixed(instanteFijo, ZoneOffset.UTC);
        ServicioDominioTransferencia servicioDominio = new ServicioDominioTransferencia();

        servicioPrecalculo = new ServicioPrecalcularTransferencia(
                repositorioCuenta,
                repositorioPrecalculo,
                servicioDominio,
                relojFijo,
                Duration.ofMinutes(5)
        );

        servicioConfirmacion = new ServicioConfirmarTransferencia(
                repositorioCuenta,
                repositorioPrecalculo,
                repositorioTransferencia,
                servicioDominio,
                puertoCoreBst,
                relojFijo,
                "123456"
        );
    }

    @Test
    @DisplayName("Camino feliz (Happy Path): precálculo válido guarda cotización y calcula saldo proyectado")
    void caminoFelizPrecalculo() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", "Juan Pérez", "10000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", "María López", "2000.00");

        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001")).thenReturn(Optional.of(origen));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001")).thenReturn(Optional.of(destino));
        when(repositorioPrecalculo.guardar(any(PrecalculoTransferencia.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ResultadoPrecalculoTransferencia resultado = servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "1001-0002-0001",
                        new BigDecimal("1500.00"), Moneda.BOB, "Pago de factura"
                )
        );

        assertThat(resultado.estado()).isEqualTo(EstadoPrecalculo.PENDIENTE);
        assertThat(resultado.comision()).isEqualByComparingTo("0.00");
        assertThat(resultado.saldoProyectadoDespues()).isEqualByComparingTo("8500.00");
        verify(repositorioPrecalculo).guardar(any(PrecalculoTransferencia.class));
    }

    @Test
    @DisplayName("Camino feliz (Happy Path): confirmación invoca Core BST, actualiza saldos y persiste transferencia")
    void caminoFelizConfirmacion() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", "Juan Pérez", "10000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", "María López", "2000.00");
        PrecalculoTransferencia precalculo = precalculoVigente("quote-ok-01", "1500.00", "0.00");

        when(repositorioTransferencia.buscarPorClaveIdempotenciaYUsuario("idem-ok-01", "CLI-001"))
                .thenReturn(Optional.empty());
        when(repositorioPrecalculo.buscarPorId("quote-ok-01")).thenReturn(Optional.of(precalculo));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001")).thenReturn(Optional.of(origen));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001")).thenReturn(Optional.of(destino));
        when(puertoCoreBst.ejecutarTransferenciaEnCore(precalculo, "idem-ok-01")).thenReturn("AUTH-BST-001");

        ResultadoConfirmacionTransferencia resultado = servicioConfirmacion.confirmar(
                new ComandoConfirmarTransferencia("CLI-001", "quote-ok-01", "123456", "idem-ok-01")
        );

        assertThat(resultado.estado()).isEqualTo(EstadoTransferencia.COMPLETADA);
        assertThat(resultado.saldoOrigenPosterior()).isEqualByComparingTo("8500.00");
        assertThat(destino.getSaldo().getMonto()).isEqualByComparingTo("3500.00");
        assertThat(resultado.reintentoIdempotente()).isFalse();

        verify(puertoCoreBst).ejecutarTransferenciaEnCore(eq(precalculo), eq("idem-ok-01"));
        verify(repositorioCuenta).guardar(origen);
        verify(repositorioCuenta).guardar(destino);
        verify(repositorioTransferencia).guardar(any(Transferencia.class));
    }

    @Test
    @DisplayName("Saldo insuficiente: debe lanzar ConflictoDominioExcepcion (409) y no invocar al Core BST")
    void debeFallarPorSaldoInsuficiente() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", "Juan Pérez", "500.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", "María López", "2000.00");

        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001")).thenReturn(Optional.of(origen));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001")).thenReturn(Optional.of(destino));

        assertThatThrownBy(() -> servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "1001-0002-0001",
                        new BigDecimal("1000.00"), Moneda.BOB, "Monto mayor al saldo"
                )
        ))
                .isInstanceOf(ConflictoDominioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("SALDO_INSUFICIENTE");

        verify(repositorioPrecalculo, never()).guardar(any());
        verifyNoInteractions(puertoCoreBst);
    }

    @Test
    @DisplayName("Cuenta inexistente: debe lanzar RecursoNoEncontradoExcepcion (404)")
    void debeFallarCuandoCuentaDestinoNoExiste() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", "Juan Pérez", "5000.00");

        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001")).thenReturn(Optional.of(origen));
        when(repositorioCuenta.buscarPorNumeroCuenta("9999-9999-9999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicioPrecalculo.precalcular(
                new ComandoPrecalcularTransferencia(
                        "CLI-001", "1001-0001-0001", "9999-9999-9999",
                        new BigDecimal("100.00"), Moneda.BOB, "Cuenta inexistente"
                )
        ))
                .isInstanceOf(RecursoNoEncontradoExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("CUENTA_DESTINO_NO_ENCONTRADA");

        verify(repositorioPrecalculo, never()).guardar(any());
    }

    @Test
    @DisplayName("Error interno del Core BST (500): no debe debitar cuentas ni persistir transferencia")
    void debeManejarErrorInternoCoreBstSinAlterarSaldos() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", "Juan Pérez", "20000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", "María López", "2000.00");
        PrecalculoTransferencia precalculo = precalculoVigente("quote-err-500", "9998.00", "5.00");

        when(repositorioTransferencia.buscarPorClaveIdempotenciaYUsuario("idem-err-500", "CLI-001"))
                .thenReturn(Optional.empty());
        when(repositorioPrecalculo.buscarPorId("quote-err-500")).thenReturn(Optional.of(precalculo));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001")).thenReturn(Optional.of(origen));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001")).thenReturn(Optional.of(destino));
        when(puertoCoreBst.ejecutarTransferenciaEnCore(precalculo, "idem-err-500"))
                .thenThrow(new ErrorCoreBstExcepcion("ERROR_CONEXION_CORE_BST", "Error técnico simulado en Core BST"));

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(
                new ComandoConfirmarTransferencia("CLI-001", "quote-err-500", "123456", "idem-err-500")
        ))
                .isInstanceOf(ErrorCoreBstExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("ERROR_CONEXION_CORE_BST");

        assertThat(origen.getSaldo().getMonto()).isEqualByComparingTo("20000.00");
        assertThat(destino.getSaldo().getMonto()).isEqualByComparingTo("2000.00");
        verify(repositorioCuenta, never()).guardar(any());
        verify(repositorioTransferencia, never()).guardar(any());
    }

    @Test
    @DisplayName("Timeout con Core BST (504): no debe debitar cuentas ni confirmar precálculo")
    void debeManejarTimeoutCoreBstSinAlterarSaldos() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", "Juan Pérez", "20000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", "María López", "2000.00");
        PrecalculoTransferencia precalculo = precalculoVigente("quote-timeout-504", "9999.00", "5.00");

        when(repositorioTransferencia.buscarPorClaveIdempotenciaYUsuario("idem-timeout-504", "CLI-001"))
                .thenReturn(Optional.empty());
        when(repositorioPrecalculo.buscarPorId("quote-timeout-504")).thenReturn(Optional.of(precalculo));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0001-0001")).thenReturn(Optional.of(origen));
        when(repositorioCuenta.buscarPorNumeroCuenta("1001-0002-0001")).thenReturn(Optional.of(destino));
        when(puertoCoreBst.ejecutarTransferenciaEnCore(precalculo, "idem-timeout-504"))
                .thenThrow(new TimeoutCoreBstExcepcion("TIMEOUT_CORE_BST", "Timeout simulado con Core BST"));

        assertThatThrownBy(() -> servicioConfirmacion.confirmar(
                new ComandoConfirmarTransferencia("CLI-001", "quote-timeout-504", "123456", "idem-timeout-504")
        ))
                .isInstanceOf(TimeoutCoreBstExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("TIMEOUT_CORE_BST");

        assertThat(precalculo.estaConfirmado()).isFalse();
        assertThat(origen.getSaldo().getMonto()).isEqualByComparingTo("20000.00");
        verify(repositorioTransferencia, never()).guardar(any());
    }

    @Test
    @DisplayName("Idempotencia: si ya existe transferencia para la clave, retorna la misma sin llamar al Core BST")
    void debeDevolverTransferenciaExistenteEnReintentoIdempotente() {
        Transferencia existente = new Transferencia(
                "tx-001", "BST-20261217-AAAAAA", "quote-ok-01", "idem-dup-01", "CLI-001",
                "1001-0001-0001", "1001-0002-0001", "María López",
                Dinero.de(new BigDecimal("1500.00"), Moneda.BOB),
                Dinero.cero(Moneda.BOB),
                Dinero.de(new BigDecimal("1500.00"), Moneda.BOB),
                "Pago", EstadoTransferencia.COMPLETADA, instanteFijo,
                Dinero.de(new BigDecimal("8500.00"), Moneda.BOB)
        );

        when(repositorioTransferencia.buscarPorClaveIdempotenciaYUsuario("idem-dup-01", "CLI-001"))
                .thenReturn(Optional.of(existente));

        ResultadoConfirmacionTransferencia resultado = servicioConfirmacion.confirmar(
                new ComandoConfirmarTransferencia("CLI-001", "quote-ok-01", "123456", "idem-dup-01")
        );

        assertThat(resultado.reintentoIdempotente()).isTrue();
        assertThat(resultado.idTransferencia()).isEqualTo("tx-001");
        verifyNoInteractions(puertoCoreBst);
        verifyNoInteractions(repositorioCuenta);
    }

    private Cuenta cuentaActiva(String numero, String idTitular, String nombre, String saldo) {
        return new Cuenta(
                numero,
                idTitular,
                nombre,
                Moneda.BOB,
                Dinero.de(new BigDecimal(saldo), Moneda.BOB),
                EstadoCuenta.ACTIVA,
                Dinero.cero(Moneda.BOB),
                fechaFija
        );
    }

    private PrecalculoTransferencia precalculoVigente(String idPrecalculo, String monto, String comision) {
        Dinero m = Dinero.de(new BigDecimal(monto), Moneda.BOB);
        Dinero c = Dinero.de(new BigDecimal(comision), Moneda.BOB);
        return new PrecalculoTransferencia(
                idPrecalculo,
                "CLI-001",
                "1001-0001-0001",
                "1001-0002-0001",
                "María López",
                m,
                c,
                m.sumar(c),
                "Transferencia prueba",
                instanteFijo,
                instanteFijo.plus(Duration.ofMinutes(5)),
                EstadoPrecalculo.PENDIENTE
        );
    }
}

