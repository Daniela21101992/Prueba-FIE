package com.banco.bst.transferencias.infraestructura.integracion;

import com.banco.bst.transferencias.dominio.excepcion.ErrorCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.TimeoutCoreBstExcepcion;
import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.puerto.PuertoCoreBst;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adaptador simulado del Core Bancario BST con idempotencia de extremo a extremo por claveIdempotencia.
 * Escenarios controlados para demostración en defensa:
 * - Monto 9999.00 -> Simula timeout persistente con Core BST (HTTP 504 Gateway Timeout).
 * - Monto 9998.00 -> Simula error interno del Core BST (HTTP 500 Internal Server Error).
 * - Monto 9997.00 -> Simula timeout 504 en el 1er intento y recuperación exitosa (200 OK) al reintentar con la MISMA Idempotency-Key.
 */
@Component
public class ClienteCoreBstSimulado implements PuertoCoreBst {

    private static final Logger log = LoggerFactory.getLogger(ClienteCoreBstSimulado.class);

    public static final BigDecimal MONTO_SIMULAR_TIMEOUT_BST = new BigDecimal("9999.00");
    public static final BigDecimal MONTO_SIMULAR_ERROR_INTERNO_BST = new BigDecimal("9998.00");
    public static final BigDecimal MONTO_SIMULAR_TIMEOUT_RECUPERABLE_BST = new BigDecimal("9997.00");

    private final Set<String> clavesConPrimerTimeout = ConcurrentHashMap.newKeySet();
    private final Map<String, String> autorizacionesPorClave = new ConcurrentHashMap<>();

    @Override
    public String ejecutarTransferenciaEnCore(PrecalculoTransferencia precalculo, String claveIdempotencia) {
        String autorizacionPrevia = autorizacionesPorClave.get(claveIdempotencia);
        if (autorizacionPrevia != null) {
            log.info("Core BST: reutilizando autorización previa idempotente [claveIdempotencia={}, auth={}]",
                    claveIdempotencia, autorizacionPrevia);
            return autorizacionPrevia;
        }

        BigDecimal monto = precalculo.getMonto().getMonto();

        if (monto.compareTo(MONTO_SIMULAR_TIMEOUT_BST) == 0) {
            log.warn("Simulación de fallo controlado: Timeout de conexión con Core BST [idPrecalculo={}, claveIdempotencia={}, monto={}]",
                    precalculo.getIdPrecalculo(), claveIdempotencia, monto);
            throw new TimeoutCoreBstExcepcion(
                    "TIMEOUT_CORE_BST",
                    "Tiempo de espera agotado al conectar con el Core BST. No se realizó ningún débito; reintente con la misma clave de idempotencia."
            );
        }

        if (monto.compareTo(MONTO_SIMULAR_ERROR_INTERNO_BST) == 0) {
            log.error("Simulación de fallo controlado: Error interno en Core BST [idPrecalculo={}, claveIdempotencia={}, monto={}]",
                    precalculo.getIdPrecalculo(), claveIdempotencia, monto);
            throw new ErrorCoreBstExcepcion(
                    "ERROR_CONEXION_CORE_BST",
                    "El Core BST devolvió un error técnico inesperado. No se realizó ningún débito."
            );
        }

        if (monto.compareTo(MONTO_SIMULAR_TIMEOUT_RECUPERABLE_BST) == 0
                && clavesConPrimerTimeout.add(claveIdempotencia)) {
            log.warn("Simulación de fallo transitorio recuperable (1er intento): Timeout Core BST [idPrecalculo={}, claveIdempotencia={}, monto={}]",
                    precalculo.getIdPrecalculo(), claveIdempotencia, monto);
            throw new TimeoutCoreBstExcepcion(
                    "TIMEOUT_CORE_BST",
                    "Tiempo de espera agotado en el primer intento con Core BST. Reintente ahora con la misma Idempotency-Key para completar de forma segura."
            );
        }

        return autorizacionesPorClave.computeIfAbsent(
                claveIdempotencia,
                k -> "AUTH-BST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
        );
    }

    public void limpiar() {
        clavesConPrimerTimeout.clear();
        autorizacionesPorClave.clear();
    }
}
