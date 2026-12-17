package com.banco.bst.transferencias.infraestructura.persistencia;

import com.banco.bst.transferencias.dominio.modelo.Transferencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioTransferencia;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class RepositorioTransferenciaEnMemoria implements RepositorioTransferencia {

    private final Map<String, Transferencia> porId = new ConcurrentHashMap<>();
    private final Map<String, Transferencia> porClaveIdempotenciaCompuesta = new ConcurrentHashMap<>();

    @Override
    public Transferencia guardar(Transferencia transferencia) {
        porId.put(transferencia.getIdTransferencia(), transferencia);
        porClaveIdempotenciaCompuesta.put(
                claveCompuesta(transferencia.getClaveIdempotencia(), transferencia.getIdUsuarioSolicitante()),
                transferencia
        );
        return transferencia;
    }

    @Override
    public Optional<Transferencia> buscarPorId(String idTransferencia) {
        return Optional.ofNullable(porId.get(idTransferencia));
    }

    @Override
    public Optional<Transferencia> buscarPorClaveIdempotenciaYUsuario(String claveIdempotencia, String idUsuario) {
        return Optional.ofNullable(porClaveIdempotenciaCompuesta.get(claveCompuesta(claveIdempotencia, idUsuario)));
    }

    public void limpiar() {
        porId.clear();
        porClaveIdempotenciaCompuesta.clear();
    }

    private String claveCompuesta(String claveIdempotencia, String idUsuario) {
        return idUsuario + "::" + claveIdempotencia;
    }
}

