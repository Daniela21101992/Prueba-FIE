package com.banco.bst.transferencias.infraestructura.persistencia;

import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioPrecalculo;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class RepositorioPrecalculoEnMemoria implements RepositorioPrecalculo {

    private final Map<String, PrecalculoTransferencia> almacenamiento = new ConcurrentHashMap<>();

    @Override
    public PrecalculoTransferencia guardar(PrecalculoTransferencia precalculo) {
        almacenamiento.put(precalculo.getIdPrecalculo(), precalculo);
        return precalculo;
    }

    @Override
    public Optional<PrecalculoTransferencia> buscarPorId(String idPrecalculo) {
        return Optional.ofNullable(almacenamiento.get(idPrecalculo));
    }

    public void limpiar() {
        almacenamiento.clear();
    }
}

