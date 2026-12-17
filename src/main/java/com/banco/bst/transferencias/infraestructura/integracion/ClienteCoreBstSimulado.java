package com.banco.bst.transferencias.infraestructura.integracion;

import com.banco.bst.transferencias.dominio.excepcion.ErrorCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.TimeoutCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.puerto.PuertoCoreBst;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Adaptador simulado del Core Bancario BST.
 * Incluye simulación de fallos controlados para demostración en defensa:
 * - Monto 9999.00 -> Simula timeout de conexión con Core BST (HTTP 504 Gateway Timeout).
 * - Monto 9998.00 -> Simula error interno del Core BST (HTTP 500 Internal Server Error).
 */
@Component
public class ClienteCoreBstSimulado implements PuertoCoreBst {

    private static final Logger log = LoggerFactory.getLogger(ClienteCoreBstSimulado.class);

    public static final BigDecimal MONTO_SIMULAR_TIMEOUT_BST = new BigDecimal("9999.00");
    public static final BigDecimal MONTO_SIMULAR_ERROR_INTERNO_BST = new BigDecimal("9998.00");

    @Override
    public String ejecutarTransferenciaEnCore(PrecalculoTransferencia precalculo, String claveIdempotencia) {
        BigDecimal monto = precalculo.getMonto().getMonto();

        if (monto.compareTo(MONTO_SIMULAR_TIMEOUT_BST) == 0) {
            log.warn("Simulación de fallo controlado: Timeout de conexión con Core BST [idPrecalculo={}, monto={}]",
                    precalculo.getIdPrecalculo(), monto);
            throw new TimeoutCoreBstExcepcion(
                    "TIMEOUT_CORE_BST",
                    "Tiempo de espera agotado al conectar con el Core BST. No se realizó ningún débito; reintente con la misma clave de idempotencia."
            );
        }

        if (monto.compareTo(MONTO_SIMULAR_ERROR_INTERNO_BST) == 0) {
            log.error("Simulación de fallo controlado: Error interno en Core BST [idPrecalculo={}, monto={}]",
                    precalculo.getIdPrecalculo(), monto);
            throw new ErrorCoreBstExcepcion(
                    "ERROR_CONEXION_CORE_BST",
                    "El Core BST devolvió un error técnico inesperado. No se realizó ningún débito."
            );
        }

        return "AUTH-BST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}

