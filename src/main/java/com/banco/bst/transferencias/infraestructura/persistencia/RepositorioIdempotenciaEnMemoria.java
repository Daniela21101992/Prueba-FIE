package com.banco.bst.transferencias.infraestructura.persistencia;

import com.banco.bst.transferencias.dominio.modelo.RegistroIdempotencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioIdempotencia;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Implementación thread-safe en memoria del control de idempotencia con estados (EN_PROCESO / COMPLETADA) y TTL.
 * Usa operaciones atómicas (ConcurrentHashMap.compute) para bloquear peticiones duplicadas concurrentes.
 */
@Repository
public class RepositorioIdempotenciaEnMemoria implements RepositorioIdempotencia {

    private final Map<String, RegistroIdempotencia> registros = new ConcurrentHashMap<>();

    @Override
    public Optional<RegistroIdempotencia> intentarReservar(RegistroIdempotencia nuevoRegistro, Instant ahora) {
        String clave = claveCompuesta(nuevoRegistro.claveIdempotencia(), nuevoRegistro.idUsuario());
        AtomicReference<RegistroIdempotencia> existenteActivo = new AtomicReference<>();

        registros.compute(clave, (k, actual) -> {
            if (actual != null && !actual.estaExpirado(ahora)) {
                existenteActivo.set(actual);
                return actual;
            }
            return nuevoRegistro;
        });

        return Optional.ofNullable(existenteActivo.get());
    }

    @Override
    public void marcarCompletado(String claveIdempotencia, String idUsuario, String idTransferencia) {
        String clave = claveCompuesta(claveIdempotencia, idUsuario);
        registros.computeIfPresent(clave, (k, actual) -> actual.completar(idTransferencia));
    }

    @Override
    public void liberarReserva(String claveIdempotencia, String idUsuario) {
        String clave = claveCompuesta(claveIdempotencia, idUsuario);
        registros.computeIfPresent(clave, (k, actual) -> actual.estaEnProceso() ? null : actual);
    }

    public void limpiar() {
        registros.clear();
    }

    private String claveCompuesta(String claveIdempotencia, String idUsuario) {
        return idUsuario + "::" + claveIdempotencia;
    }
}

