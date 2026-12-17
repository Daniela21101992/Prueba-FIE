package com.banco.bst.transferencias.infraestructura.persistencia;

import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.Dinero;
import com.banco.bst.transferencias.dominio.modelo.EstadoCuenta;
import com.banco.bst.transferencias.dominio.modelo.Moneda;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementación en memoria de RepositorioCuenta con cuentas ficticias precargadas para demostración y pruebas.
 */
@Repository
public class RepositorioCuentaEnMemoria implements RepositorioCuenta {

    private final Map<String, Cuenta> almacenamiento = new ConcurrentHashMap<>();

    public RepositorioCuentaEnMemoria() {
        cargarCuentasDemo();
    }

    public final void cargarCuentasDemo() {
        almacenamiento.clear();
        LocalDate hoy = LocalDate.now();

        // Cliente CLI-001 (Juan Pérez) - 2 cuentas propias en BOB y 1 en USD
        guardar(new Cuenta(
                "1001-0001-0001",
                "CLI-001",
                "Juan Pérez Mamani",
                Moneda.BOB,
                Dinero.de(new BigDecimal("25000.00"), Moneda.BOB),
                EstadoCuenta.ACTIVA,
                Dinero.cero(Moneda.BOB),
                hoy
        ));
        guardar(new Cuenta(
                "1001-0001-0002",
                "CLI-001",
                "Juan Pérez Mamani",
                Moneda.BOB,
                Dinero.de(new BigDecimal("4500.00"), Moneda.BOB),
                EstadoCuenta.ACTIVA,
                Dinero.cero(Moneda.BOB),
                hoy
        ));
        guardar(new Cuenta(
                "1001-0001-0003",
                "CLI-001",
                "Juan Pérez Mamani",
                Moneda.USD,
                Dinero.de(new BigDecimal("3500.00"), Moneda.USD),
                EstadoCuenta.ACTIVA,
                Dinero.cero(Moneda.USD),
                hoy
        ));

        // Cliente CLI-002 (María López) - Cuentas activas en BOB y USD (tercero en BST)
        guardar(new Cuenta(
                "1001-0002-0001",
                "CLI-002",
                "María López Quispe",
                Moneda.BOB,
                Dinero.de(new BigDecimal("12000.00"), Moneda.BOB),
                EstadoCuenta.ACTIVA,
                Dinero.cero(Moneda.BOB),
                hoy
        ));
        guardar(new Cuenta(
                "1001-0002-0002",
                "CLI-002",
                "María López Quispe",
                Moneda.USD,
                Dinero.de(new BigDecimal("1800.00"), Moneda.USD),
                EstadoCuenta.ACTIVA,
                Dinero.cero(Moneda.USD),
                hoy
        ));

        // Cliente CLI-003 (Carlos Rojas) - Cuenta bloqueada para pruebas de reglas de negocio
        guardar(new Cuenta(
                "1001-0003-0001",
                "CLI-003",
                "Carlos Rojas Torrez",
                Moneda.BOB,
                Dinero.de(new BigDecimal("8000.00"), Moneda.BOB),
                EstadoCuenta.BLOQUEADA,
                Dinero.cero(Moneda.BOB),
                hoy
        ));
    }

    @Override
    public Optional<Cuenta> buscarPorNumeroCuenta(String numeroCuenta) {
        return Optional.ofNullable(almacenamiento.get(numeroCuenta));
    }

    @Override
    public List<Cuenta> buscarPorIdTitular(String idTitular) {
        return almacenamiento.values().stream()
                .filter(cuenta -> cuenta.perteneceA(idTitular))
                .toList();
    }

    @Override
    public void guardar(Cuenta cuenta) {
        almacenamiento.put(cuenta.getNumeroCuenta(), cuenta);
    }
}

