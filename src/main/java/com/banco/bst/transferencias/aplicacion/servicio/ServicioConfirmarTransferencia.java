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
import com.banco.bst.transferencias.dominio.modelo.RegistroIdempotencia;
import com.banco.bst.transferencias.dominio.modelo.Transferencia;
import com.banco.bst.transferencias.dominio.puerto.PuertoCoreBst;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioCuenta;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioIdempotencia;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioPrecalculo;
import com.banco.bst.transferencias.dominio.repositorio.RepositorioTransferencia;
import com.banco.bst.transferencias.dominio.servicio.ServicioDominioTransferencia;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio de aplicación que orquesta la confirmación atómica e idempotente de una transferencia interna,
 * con reserva previa EN_PROCESO (anti doble clic), TTL configurable y autorización síncrona en Core BST.
 */
public class ServicioConfirmarTransferencia implements CasoUsoConfirmarTransferencia {

    private static final DateTimeFormatter FORMATO_FECHA_COMPROBANTE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Duration VIGENCIA_IDEMPOTENCIA_DEFECTO = Duration.ofHours(24);

    private final RepositorioCuenta repositorioCuenta;
    private final RepositorioPrecalculo repositorioPrecalculo;
    private final RepositorioTransferencia repositorioTransferencia;
    private final RepositorioIdempotencia repositorioIdempotencia;
    private final ServicioDominioTransferencia servicioDominio;
    private final PuertoCoreBst puertoCoreBst;
    private final Clock reloj;
    private final String otpValidoDemo;
    private final Duration vigenciaIdempotencia;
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
        this(
                repositorioCuenta,
                repositorioPrecalculo,
                repositorioTransferencia,
                null,
                servicioDominio,
                puertoCoreBst,
                reloj,
                otpValidoDemo,
                VIGENCIA_IDEMPOTENCIA_DEFECTO
        );
    }

    public ServicioConfirmarTransferencia(
            RepositorioCuenta repositorioCuenta,
            RepositorioPrecalculo repositorioPrecalculo,
            RepositorioTransferencia repositorioTransferencia,
            RepositorioIdempotencia repositorioIdempotencia,
            ServicioDominioTransferencia servicioDominio,
            PuertoCoreBst puertoCoreBst,
            Clock reloj,
            String otpValidoDemo,
            Duration vigenciaIdempotencia
    ) {
        this.repositorioCuenta = repositorioCuenta;
        this.repositorioPrecalculo = repositorioPrecalculo;
        this.repositorioTransferencia = repositorioTransferencia;
        this.repositorioIdempotencia = repositorioIdempotencia;
        this.servicioDominio = servicioDominio;
        this.puertoCoreBst = puertoCoreBst;
        this.reloj = reloj;
        this.otpValidoDemo = otpValidoDemo;
        this.vigenciaIdempotencia = vigenciaIdempotencia != null ? vigenciaIdempotencia : VIGENCIA_IDEMPOTENCIA_DEFECTO;
    }

    @Override
    public ResultadoConfirmacionTransferencia confirmar(ComandoConfirmarTransferencia comando) {
        Instant instanteEntrada = Instant.now(reloj);
        boolean reservaAdquirida = false;

        // 1. Reserva atómica EN_PROCESO (bloquea doble clic concurrente y valida TTL/conflicto).
        if (repositorioIdempotencia != null) {
            RegistroIdempotencia nuevaReserva = RegistroIdempotencia.iniciar(
                    comando.claveIdempotencia(),
                    comando.idUsuarioAutenticado(),
                    comando.idPrecalculo(),
                    instanteEntrada,
                    instanteEntrada.plus(vigenciaIdempotencia)
            );
            Optional<RegistroIdempotencia> existente = repositorioIdempotencia.intentarReservar(nuevaReserva, instanteEntrada);
            if (existente.isPresent()) {
                return resolverRegistroIdempotenteExistente(existente.get(), comando);
            }
            reservaAdquirida = true;
        }

        try {
            synchronized (bloqueoEjecucion) {
                // Respaldo de idempotencia en repositorio de transferencias (cuando no hay RepositorioIdempotencia inyectado).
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
                    if (reservaAdquirida) {
                        repositorioIdempotencia.marcarCompletado(
                                comando.claveIdempotencia(),
                                comando.idUsuarioAutenticado(),
                                existente.getIdTransferencia()
                        );
                        reservaAdquirida = false;
                    }
                    return ResultadoConfirmacionTransferencia.desde(existente, true);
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
                cuentaDestino.acreditar(precalculo.getMontoAcreditar());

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
                        precalculo.getConversion(),
                        precalculo.getGlosa(),
                        EstadoTransferencia.COMPLETADA,
                        ahora,
                        cuentaOrigen.getSaldo()
                );

                repositorioTransferencia.guardar(transferencia);
                if (reservaAdquirida) {
                    repositorioIdempotencia.marcarCompletado(
                            comando.claveIdempotencia(),
                            comando.idUsuarioAutenticado(),
                            idTransferencia
                    );
                    reservaAdquirida = false;
                }
                return ResultadoConfirmacionTransferencia.desde(transferencia, false);
            }
        } catch (RuntimeException ex) {
            if (reservaAdquirida) {
                repositorioIdempotencia.liberarReserva(
                        comando.claveIdempotencia(),
                        comando.idUsuarioAutenticado()
                );
            }
            throw ex;
        }
    }

    private ResultadoConfirmacionTransferencia resolverRegistroIdempotenteExistente(
            RegistroIdempotencia registro,
            ComandoConfirmarTransferencia comando
    ) {
        if (!registro.correspondeAPrecalculo(comando.idPrecalculo())) {
            throw new ConflictoDominioExcepcion(
                    "CONFLICTO_CLAVE_IDEMPOTENCIA",
                    "La clave de idempotencia ya fue utilizada para un precálculo diferente."
            );
        }

        if (registro.estaEnProceso()) {
            throw new ConflictoDominioExcepcion(
                    "OPERACION_EN_PROCESO",
                    "Ya existe una confirmación en curso con esta clave de idempotencia. Espere unos segundos y consulte el comprobante."
            );
        }

        Transferencia transferencia = Optional.ofNullable(registro.idTransferencia())
                .flatMap(repositorioTransferencia::buscarPorId)
                .or(() -> repositorioTransferencia.buscarPorClaveIdempotenciaYUsuario(
                        comando.claveIdempotencia(),
                        comando.idUsuarioAutenticado()
                ))
                .orElseThrow(() -> new ConflictoDominioExcepcion(
                        "CONFLICTO_CLAVE_IDEMPOTENCIA",
                        "La clave de idempotencia ya fue procesada pero no se encontró el comprobante asociado."
                ));

        return ResultadoConfirmacionTransferencia.desde(transferencia, true);
    }

    private String generarNumeroComprobante(LocalDate fechaOperativa, String idTransferencia) {
        String sufijo = idTransferencia.replace("-", "").substring(0, 6).toUpperCase();
        return "BST-" + fechaOperativa.format(FORMATO_FECHA_COMPROBANTE) + "-" + sufijo;
    }
}
