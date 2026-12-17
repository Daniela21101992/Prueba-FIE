package com.banco.bst.transferencias.aplicacion.servicio;

import com.banco.bst.transferencias.aplicacion.dto.ComandoConfirmarTransferencia;
import com.banco.bst.transferencias.aplicacion.dto.ResultadoConfirmacionTransferencia;
import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConfirmarTransferencia;
import com.banco.bst.transferencias.dominio.excepcion.AutorizacionDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ConflictoDominioExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.RecursoNoEncontradoExcepcion;
import com.banco.bst.transferencias.dominio.excepcion.ReglaNegocioExcepcion;
import com.banco.bst.transferencias.dominio.modelo.Cuenta;
import com.banco.bst.transferencias.dominio.modelo.EstadoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.PrecalculoTransferencia;
import com.banco.bst.transferencias.dominio.modelo.Transferencia;
import com.banco.bst.transferencias.dominio.puerto.PuertoCoreBst;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioPrecalculo;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioTransferencia;
import com.banco.bst.transferencias.dominio.servicio.ServicioDominioTransferencia;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio de aplicación que orquesta la confirmación atómica e idempotente de una transferencia interna,
 * delegando la autorización síncrona al Core BST mediante PuertoCoreBst.
 */
public class ServicioConfirmarTransferencia implements CasoUsoConfirmarTransferencia {

    private static final DateTimeFormatter FORMATO_FECHA_COMPROBANTE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final RepositorioCuenta repositorioCuenta;
    private final RepositorioPrecalculo repositorioPrecalculo;
    private final RepositorioTransferencia repositorioTransferencia;
    private final ServicioDominioTransferencia servicioDominio;
    private final PuertoCoreBst puertoCoreBst;
    private final Clock reloj;
    private final String otpValidoDemo;
    private final Object bloqueoEjecucion = new Object();

    public ServicioConfirmarTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioPrecalculo repositorioPrecalculo,
            RepositorioTransferencia repositorioTransferencia,
            ServicioDominioTransferencia servicioDominio,
            PuertoCoreBst puertoCoreBst,
            Clock reloj,
            String otpValidoDemo
    ) {
        this.repositorioCuenta = repositorioCuenta;
        this.repositorioPrecalculo = repositorioPrecalculo;
        this.repositorioTransferencia = repositorioTransferencia;
        this.servicioDominio = servicioDominio;
        this.puertoCoreBst = puertoCoreBst;
        this.reloj = reloj;
        this.otpValidoDemo = otpValidoDemo;
    }

    @Override
    public ResultadoConfirmacionTransferencia confirmar(ComandoConfirmarTransferencia comando) {
        synchronized (bloqueoEjecucion) {
            // 1. Control de idempotencia: evita doble débito ante reintentos de red.
            Optional<Transferencia> existentePorClave = repositorioTransferencia.buscarPorClaveIdempotenciaYUsuario(
                    comando.claveIdempotencia(),
                    comando.idUsuarioAutenticado()
            );
            if (existentePorClave.isPresent()) {
                Transferencia existente = existentePorClave.get();
                if (!existente.getIdPrecalculo().equals(comando.idPrecalculo())) {
                    throw new ConflictoDominioExcepcion(
                            "CONFLICTO_CLAVE_IDEMPOTENCIA",
                            "La clave de idempotencia ya fue utilizada para un precálculo diferente."
                    );
                }
                return convertirAResultado(existente, true);
            }

            // 2. Recuperar y validar existencia, propiedad y estado del precálculo.
            PrecalculoTransferencia precalculo = repositorioPrecalculo.buscarPorId(comando.idPrecalculo())
                    .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                            "PRECALCULO_NO_ENCONTRADO",
                            "No se encontró el precálculo indicado: " + comando.idPrecalculo()
                    ));

            if (!precalculo.perteneceA(comando.idUsuarioAutenticado())) {
                throw new AutorizacionDominioExcepcion(
                        "PRECALCULO_NO_PERTENECE_AL_CLIENTE",
                        "El precálculo no pertenece al cliente autenticado."
                );
            }

            if (precalculo.estaConfirmado()) {
                throw new ConflictoDominioExcepcion(
                        "PRECALCULO_YA_CONFIRMADO",
                        "El precálculo ya fue confirmado anteriormente."
                );
            }

            Instant ahora = Instant.now(reloj);
            if (precalculo.estaExpirado(ahora)) {
                precalculo.marcarExpirado();
                repositorioPrecalculo.guardar(precalculo);
                throw new ReglaNegocioExcepcion(
                        "PRECALCULO_EXPIRADO",
                        "El precálculo ha expirado. Debe generar un nuevo precálculo para continuar."
                );
            }

            // 3. Validar segundo factor (OTP simulado).
            if (!otpValidoDemo.equals(comando.codigoOtp())) {
                throw new ReglaNegocioExcepcion(
                        "OTP_INVALIDO",
                        "El código de verificación (OTP) es inválido."
                );
            }

            // 4. Re-validar reglas de negocio al momento de confirmar (el saldo o estado pudo cambiar).
            Cuenta cuentaOrigen = repositorioCuenta.buscarPorNumeroCuenta(precalculo.getCuentaOrigen())
                    .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                            "CUENTA_ORIGEN_NO_ENCONTRADA",
                            "No se encontró la cuenta de origen: " + precalculo.getCuentaOrigen()
                    ));

            Cuenta cuentaDestino = repositorioCuenta.buscarPorNumeroCuenta(precalculo.getCuentaDestino())
                    .orElseThrow(() -> new RecursoNoEncontradoExcepcion(
                            "CUENTA_DESTINO_NO_ENCONTRADA",
                            "No se encontró la cuenta de destino: " + precalculo.getCuentaDestino()
                    ));

            LocalDate fechaOperativa = LocalDate.ofInstant(ahora, reloj.getZone());
            servicioDominio.validarYCalcularComision(
                    comando.idUsuarioAutenticado(),
                    cuentaOrigen,
                    cuentaDestino,
                    precalculo.getMonto(),
                    fechaOperativa
            );

            // 5. Invocar al Core BST antes de alterar saldos locales (si ocurre timeout/error, nada se debita).
            puertoCoreBst.ejecutarTransferenciaEnCore(precalculo, comando.claveIdempotencia());

            // 6. Ejecutar débito y crédito atómicos (en producción: transacción ACID + bloqueo pesimista FOR UPDATE).
            cuentaOrigen.debitar(precalculo.getTotalDebitar(), precalculo.getMonto(), fechaOperativa);
            cuentaDestino.acreditar(precalculo.getMonto());

            repositorioCuenta.guardar(cuentaOrigen);
            repositorioCuenta.guardar(cuentaDestino);

            precalculo.marcarConfirmado();
            repositorioPrecalculo.guardar(precalculo);

            String idTransferencia = UUID.randomUUID().toString();
            String numeroComprobante = generarNumeroComprobante(fechaOperativa, idTransferencia);

            Transferencia transferencia = new Transferencia(
                    idTransferencia,
                    numeroComprobante,
                    precalculo.getIdPrecalculo(),
                    comando.claveIdempotencia(),
                    comando.idUsuarioAutenticado(),
                    cuentaOrigen.getNumeroCuenta(),
                    cuentaDestino.getNumeroCuenta(),
                    cuentaDestino.getNombreTitular(),
                    precalculo.getMonto(),
                    precalculo.getComision(),
                    precalculo.getTotalDebitar(),
                    precalculo.getGlosa(),
                    EstadoTransferencia.COMPLETADA,
                    ahora,
                    cuentaOrigen.getSaldo()
            );

            repositorioTransferencia.guardar(transferencia);
            return convertirAResultado(transferencia, false);
        }
    }

    private String generarNumeroComprobante(LocalDate fechaOperativa, String idTransferencia) {
        String sufijo = idTransferencia.replace("-", "").substring(0, 6).toUpperCase();
        return "BST-" + fechaOperativa.format(FORMATO_FECHA_COMPROBANTE) + "-" + sufijo;
    }

    private ResultadoConfirmacionTransferencia convertirAResultado(
            Transferencia transferencia,
            boolean reintentoIdempotente
    ) {
        return new ResultadoConfirmacionTransferencia(
                transferencia.getIdTransferencia(),
                transferencia.getNumeroComprobante(),
                transferencia.getIdPrecalculo(),
                transferencia.getEstado(),
                transferencia.getCuentaOrigen(),
                transferencia.getCuentaDestino(),
                transferencia.getNombreTitularDestino(),
                transferencia.getMonto().getMonto(),
                transferencia.getComision().getMonto(),
                transferencia.getTotalDebitar().getMonto(),
                transferencia.getMonto().getMoneda(),
                transferencia.getGlosa(),
                transferencia.getEjecutadoEn(),
                transferencia.getSaldoOrigenPosterior().getMonto(),
                reintentoIdempotente
        );
    }
}
