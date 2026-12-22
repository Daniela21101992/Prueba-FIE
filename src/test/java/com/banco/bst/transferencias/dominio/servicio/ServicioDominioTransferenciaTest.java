package com.banco.bst.transferencias.dominio.servicio;

import com.banco.bst.transferencias.dominio.excepcion.AutorizacionDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ConflictoDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ReglaNegocioExcepcion;
import com.banco.bst.transferencias.dominio.modelo.ConversionMoneda;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.EstadoCuenta;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicioDominioTransferenciaTest {

    private ServicioDominioTransferencia servicioDominio;
    private LocalDate hoy;

    @BeforeEach
    void inicializar() {
        servicioDominio = new ServicioDominioTransferencia();
        hoy = LocalDate.of(2026, 12, 16);
    }

    @Test
    @DisplayName("Transferencia entre cuentas propias del mismo titular debe tener comisión 0.00")
    void debeRetornarComisionCeroParaCuentasPropias() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "20000.00");
        Cuenta destino = cuentaActiva("1001-0001-0002", "CLI-001", Moneda.BOB, "1000.00");

        Dinero comision = servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("10000.00"), Moneda.BOB),
                hoy
        );

        assertThat(comision).isEqualTo(Dinero.cero(Moneda.BOB));
    }

    @Test
    @DisplayName("Transferencia a terceros mayor a 5000 BOB debe aplicar comisión fija de 5.00 BOB")
    void debeAplicarComisionFijaParaTercerosSobreUmbral() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "20000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", Moneda.BOB, "1000.00");

        Dinero comision = servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("6000.00"), Moneda.BOB),
                hoy
        );

        assertThat(comision).isEqualTo(Dinero.de(new BigDecimal("5.00"), Moneda.BOB));
    }

    @Test
    @DisplayName("Debe rechazar cuando la cuenta de origen no pertenece al usuario autenticado")
    void debeRechazarCuentaOrigenAjena() {
        Cuenta origen = cuentaActiva("1001-0002-0001", "CLI-002", Moneda.BOB, "10000.00");
        Cuenta destino = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "1000.00");

        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("500.00"), Moneda.BOB),
                hoy
        ))
                .isInstanceOf(AutorizacionDominioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("CUENTA_NO_PERTENECE_AL_CLIENTE");
    }

    @Test
    @DisplayName("Debe rechazar transferencia a la misma cuenta")
    void debeRechazarTransferenciaMismaCuenta() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "10000.00");

        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                origen,
                Dinero.de(new BigDecimal("100.00"), Moneda.BOB),
                hoy
        ))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("TRANSFERENCIA_MISMA_CUENTA");
    }

    @Test
    @DisplayName("Debe rechazar cuando la cuenta de destino está bloqueada")
    void debeRechazarCuentaDestinoBloqueada() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "10000.00");
        Cuenta destino = new Cuenta(
                "1001-0003-0001",
                "CLI-003",
                "Carlos Rojas",
                Moneda.BOB,
                Dinero.de(new BigDecimal("500.00"), Moneda.BOB),
                EstadoCuenta.BLOQUEADA,
                Dinero.cero(Moneda.BOB),
                hoy
        );

        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("200.00"), Moneda.BOB),
                hoy
        ))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("CUENTA_DESTINO_INACTIVA");
    }

    @Test
    @DisplayName("Debe rechazar cuando la moneda solicitada no coincide con la cuenta de origen")
    void debeRechazarMonedaIncompatibleConCuentaOrigen() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "10000.00");
        Cuenta destino = cuentaActiva("1001-0002-0002", "CLI-002", Moneda.USD, "1000.00");

        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("500.00"), Moneda.USD),
                hoy
        ))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("MONEDA_INCOMPATIBLE");
    }

    @Test
    @DisplayName("Conversión USD -> BOB debe aplicar tipo de cambio 6.86 y acreditar monto convertido")
    void debeConvertirUsdABobConTipoCambioCompra() {
        ConversionMoneda conversion = servicioDominio.calcularConversion(
                Dinero.de(new BigDecimal("100.00"), Moneda.USD),
                Moneda.BOB
        );

        assertThat(conversion.monedaDestino()).isEqualTo(Moneda.BOB);
        assertThat(conversion.tipoCambio()).isEqualByComparingTo("6.86");
        assertThat(conversion.montoAcreditar()).isEqualTo(Dinero.de(new BigDecimal("686.00"), Moneda.BOB));
    }

    @Test
    @DisplayName("Conversión BOB -> USD debe aplicar tipo de cambio 6.96 y acreditar monto convertido")
    void debeConvertirBobAUsdConTipoCambioVenta() {
        ConversionMoneda conversion = servicioDominio.calcularConversion(
                Dinero.de(new BigDecimal("696.00"), Moneda.BOB),
                Moneda.USD
        );

        assertThat(conversion.monedaDestino()).isEqualTo(Moneda.USD);
        assertThat(conversion.tipoCambio()).isEqualByComparingTo("6.96");
        assertThat(conversion.montoAcreditar()).isEqualTo(Dinero.de(new BigDecimal("100.00"), Moneda.USD));
    }

    @Test
    @DisplayName("Debe rechazar cuando el saldo cubre el monto pero no alcanza para la comisión")
    void debeRechazarSaldoInsuficienteIncluyendoComision() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "6000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", Moneda.BOB, "1000.00");

        // Monto 6000.00 + comisión 5.00 = 6005.00 > saldo 6000.00
        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("6000.00"), Moneda.BOB),
                hoy
        ))
                .isInstanceOf(ConflictoDominioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("SALDO_INSUFICIENTE");
    }

    @Test
    @DisplayName("Debe rechazar cuando el monto supera el límite máximo por operación")
    void debeRechazarMontoSobreLimiteOperacion() {
        Cuenta origen = cuentaActiva("1001-0001-0001", "CLI-001", Moneda.BOB, "90000.00");
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", Moneda.BOB, "1000.00");

        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("50000.01"), Moneda.BOB),
                hoy
        ))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("MONTO_SUPERA_LIMITE_OPERACION");
    }

    @Test
    @DisplayName("Debe rechazar cuando se excede el límite diario acumulado")
    void debeRechazarCuandoSuperaLimiteDiario() {
        Cuenta origen = new Cuenta(
                "1001-0001-0001",
                "CLI-001",
                "Juan Pérez",
                Moneda.BOB,
                Dinero.de(new BigDecimal("90000.00"), Moneda.BOB),
                EstadoCuenta.ACTIVA,
                Dinero.de(new BigDecimal("85000.00"), Moneda.BOB),
                hoy
        );
        Cuenta destino = cuentaActiva("1001-0002-0001", "CLI-002", Moneda.BOB, "1000.00");

        assertThatThrownBy(() -> servicioDominio.validarYCalcularComision(
                "CLI-001",
                origen,
                destino,
                Dinero.de(new BigDecimal("20000.00"), Moneda.BOB),
                hoy
        ))
                .isInstanceOf(ReglaNegocioExcepcion.class)
                .extracting("codigoError")
                .isEqualTo("LIMITE_DIARIO_EXCEDIDO");
    }

    private Cuenta cuentaActiva(String numero, String idTitular, Moneda moneda, String saldo) {
        return new Cuenta(
                numero,
                idTitular,
                "Titular " + idTitular,
                moneda,
                Dinero.de(new BigDecimal(saldo), moneda),
                EstadoCuenta.ACTIVA,
                Dinero.cero(moneda),
                hoy
        );
    }
}

