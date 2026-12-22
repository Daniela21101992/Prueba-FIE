package com.banco.bst.transferencias.infraestructura.web.controlador;

import com.banco.bst.transferencias.infraestructura.integracion.ClienteCoreBstSimulado;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioCuentaEnMemoria;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioIdempotenciaEnMemoria;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioPrecalculoEnMemoria;
import com.banco.bst.transferencias.infraestructura.persistencia.RepositorioTransferenciaEnMemoria;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ControladorTransferenciasIntegracionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RepositorioCuentaEnMemoria repositorioCuenta;

    @Autowired
    private RepositorioPrecalculoEnMemoria repositorioPrecalculo;

    @Autowired
    private RepositorioTransferenciaEnMemoria repositorioTransferencia;

    @Autowired
    private RepositorioIdempotenciaEnMemoria repositorioIdempotencia;

    @Autowired
    private ClienteCoreBstSimulado clienteCoreBstSimulado;

    @BeforeEach
    void reiniciarEstado() {
        repositorioCuenta.cargarCuentasDemo();
        repositorioPrecalculo.limpiar();
        repositorioTransferencia.limpiar();
        repositorioIdempotencia.limpiar();
        clienteCoreBstSimulado.limpiar();
    }

    @Test
    @DisplayName("Camino feliz E2E: /precalculo -> /confirmacion (200 OK) -> reintento idempotente -> consulta")
    void debeEjecutarFlujoCompletoTransferenciaInterna() throws Exception {
        String cuerpoPrecalculo = """
                {
                  "cuentaOrigen": "1001-0001-0001",
                  "cuentaDestino": "1001-0002-0001",
                  "monto": 1500.00,
                  "moneda": "BOB",
                  "glosa": "Pago de alquiler marzo"
                }
                """;

        MvcResult resultadoPrecalculo = mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoPrecalculo))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Id-Correlacion"))
                .andExpect(jsonPath("$.idPrecalculo", notNullValue()))
                .andExpect(jsonPath("$.comision").value(0.00))
                .andExpect(jsonPath("$.totalDebitar").value(1500.00))
                .andExpect(jsonPath("$.monedaDestino").value("BOB"))
                .andExpect(jsonPath("$.tipoCambio").value(1.00))
                .andExpect(jsonPath("$.montoAcreditar").value(1500.00))
                .andExpect(jsonPath("$.saldoProyectadoDespues").value(23500.00))
                .andReturn();

        JsonNode jsonPrecalculo = objectMapper.readTree(resultadoPrecalculo.getResponse().getContentAsString());
        String idPrecalculo = jsonPrecalculo.get("idPrecalculo").asText();

        String cuerpoConfirmacion = """
                {
                  "idPrecalculo": "%s",
                  "codigoOtp": "123456"
                }
                """.formatted(idPrecalculo);

        MvcResult resultadoConfirmacion = mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-e2e-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Key", "idem-e2e-001"))
                .andExpect(header().string("X-Reintento-Idempotente", "false"))
                .andExpect(jsonPath("$.idTransferencia", notNullValue()))
                .andExpect(jsonPath("$.numeroComprobante", notNullValue()))
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.monedaDestino").value("BOB"))
                .andExpect(jsonPath("$.tipoCambio").value(1.00))
                .andExpect(jsonPath("$.montoAcreditar").value(1500.00))
                .andExpect(jsonPath("$.saldoOrigenPosterior").value(23500.00))
                .andExpect(jsonPath("$.reintentoIdempotente").value(false))
                .andReturn();

        String idTransferencia = objectMapper.readTree(resultadoConfirmacion.getResponse().getContentAsString())
                .get("idTransferencia").asText();

        // Reintento idempotente: debe devolver 200 OK sin volver a debitar
        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-e2e-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Key", "idem-e2e-001"))
                .andExpect(header().string("X-Reintento-Idempotente", "true"))
                .andExpect(jsonPath("$.idTransferencia").value(idTransferencia))
                .andExpect(jsonPath("$.reintentoIdempotente").value(true))
                .andExpect(jsonPath("$.saldoOrigenPosterior").value(23500.00));

        // Consulta del comprobante por ID
        mockMvc.perform(get("/api/v1/transferencias/" + idTransferencia)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idTransferencia").value(idTransferencia))
                .andExpect(jsonPath("$.monto").value(1500.00));
    }

    @Test
    @DisplayName("Simulación de fallo controlado (monto 9999): debe devolver 504 Gateway Timeout con Core BST")
    void debeDevolver504PorTimeoutCoreBstConMonto9999() throws Exception {
        String cuerpoPrecalculo = """
                {
                  "cuentaOrigen": "1001-0001-0001",
                  "cuentaDestino": "1001-0002-0001",
                  "monto": 9999.00,
                  "moneda": "BOB",
                  "glosa": "Prueba timeout Core BST"
                }
                """;

        MvcResult resultadoPrecalculo = mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoPrecalculo))
                .andExpect(status().isOk())
                .andReturn();

        String idPrecalculo = objectMapper.readTree(resultadoPrecalculo.getResponse().getContentAsString())
                .get("idPrecalculo").asText();

        String cuerpoConfirmacion = """
                {
                  "idPrecalculo": "%s",
                  "codigoOtp": "123456"
                }
                """.formatted(idPrecalculo);

        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-timeout-9999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.estadoHttp").value(504))
                .andExpect(jsonPath("$.codigoError").value("TIMEOUT_CORE_BST"));
    }

    @Test
    @DisplayName("Simulación de error interno (monto 9998): debe devolver 500 Internal Server Error")
    void debeDevolver500PorErrorInternoCoreBstConMonto9998() throws Exception {
        String cuerpoPrecalculo = """
                {
                  "cuentaOrigen": "1001-0001-0001",
                  "cuentaDestino": "1001-0002-0001",
                  "monto": 9998.00,
                  "moneda": "BOB",
                  "glosa": "Prueba error interno Core BST"
                }
                """;

        MvcResult resultadoPrecalculo = mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoPrecalculo))
                .andExpect(status().isOk())
                .andReturn();

        String idPrecalculo = objectMapper.readTree(resultadoPrecalculo.getResponse().getContentAsString())
                .get("idPrecalculo").asText();

        String cuerpoConfirmacion = """
                {
                  "idPrecalculo": "%s",
                  "codigoOtp": "123456"
                }
                """.formatted(idPrecalculo);

        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-error-9998")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.estadoHttp").value(500))
                .andExpect(jsonPath("$.codigoError").value("ERROR_CONEXION_CORE_BST"));
    }

    @Test
    @DisplayName("Debe devolver 401 si no se envía el encabezado Authorization Bearer")
    void debeDevolver401SinTokenBearer() throws Exception {
        mockMvc.perform(get("/api/v1/cuentas"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigoError").value("TOKEN_REQUERIDO"));
    }

    @Test
    @DisplayName("Debe devolver 400 con detalle de erroresCampos cuando la solicitud incumple validaciones")
    void debeDevolver400ConErroresDeCampos() throws Exception {
        String cuerpoInvalido = """
                {
                  "cuentaOrigen": "123",
                  "cuentaDestino": null,
                  "monto": -50,
                  "moneda": "BOB",
                  "glosa": "ab"
                }
                """;

        mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigoError").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.erroresCampos", hasSize(4)));
    }

    @Test
    @DisplayName("Debe devolver 403 cuando el cliente intenta debitar una cuenta que no le pertenece")
    void debeDevolver403PorCuentaOrigenAjena() throws Exception {
        String cuerpo = """
                {
                  "cuentaOrigen": "1001-0002-0001",
                  "cuentaDestino": "1001-0001-0001",
                  "monto": 100.00,
                  "moneda": "BOB",
                  "glosa": "Intento no autorizado"
                }
                """;

        mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigoError").value("CUENTA_NO_PERTENECE_AL_CLIENTE"));
    }

    @Test
    @DisplayName("Debe devolver 404 cuando la cuenta destino no existe")
    void debeDevolver404PorCuentaDestinoInexistente() throws Exception {
        String cuerpo = """
                {
                  "cuentaOrigen": "1001-0001-0001",
                  "cuentaDestino": "9999-9999-9999",
                  "monto": 100.00,
                  "moneda": "BOB",
                  "glosa": "Cuenta inexistente"
                }
                """;

        mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigoError").value("CUENTA_DESTINO_NO_ENCONTRADA"));
    }

    @Test
    @DisplayName("Debe devolver 409 Conflict cuando el saldo es insuficiente")
    void debeDevolver409PorSaldoInsuficiente() throws Exception {
        String cuerpo = """
                {
                  "cuentaOrigen": "1001-0001-0002",
                  "cuentaDestino": "1001-0002-0001",
                  "monto": 5000.00,
                  "moneda": "BOB",
                  "glosa": "Monto mayor al saldo"
                }
                """;

        mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.estadoHttp").value(409))
                .andExpect(jsonPath("$.codigoError").value("SALDO_INSUFICIENTE"));
    }

    @Test
    @DisplayName("Debe devolver 400 cuando falta el encabezado Idempotency-Key en /confirmacion")
    void debeDevolver400SinEncabezadoIdempotencia() throws Exception {
        String cuerpo = """
                {
                  "idPrecalculo": "cualquier-id",
                  "codigoOtp": "123456"
                }
                """;

        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigoError").value("ENCABEZADO_OBLIGATORIO_FALTANTE"));
    }

    @Test
    @DisplayName("Transferencia multimoneda USD -> BOB: debe aplicar tipo de cambio 6.86 y acreditar 686.00 BOB")
    void debeEjecutarTransferenciaConTipoCambioUsdABob() throws Exception {
        // 1001-0001-0003 (CLI-001, USD, 3500.00) -> 1001-0002-0001 (CLI-002, BOB, 12000.00)
        String cuerpoPrecalculo = """
                {
                  "cuentaOrigen": "1001-0001-0003",
                  "cuentaDestino": "1001-0002-0001",
                  "monto": 100.00,
                  "moneda": "USD",
                  "glosa": "Transferencia USD a BOB con tipo de cambio"
                }
                """;

        MvcResult resultadoPrecalculo = mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoPrecalculo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moneda").value("USD"))
                .andExpect(jsonPath("$.monedaDestino").value("BOB"))
                .andExpect(jsonPath("$.tipoCambio").value(6.86))
                .andExpect(jsonPath("$.montoAcreditar").value(686.00))
                .andExpect(jsonPath("$.totalDebitar").value(100.00))
                .andExpect(jsonPath("$.saldoProyectadoDespues").value(3400.00))
                .andReturn();

        String idPrecalculo = objectMapper.readTree(resultadoPrecalculo.getResponse().getContentAsString())
                .get("idPrecalculo").asText();

        String cuerpoConfirmacion = """
                {
                  "idPrecalculo": "%s",
                  "codigoOtp": "123456"
                }
                """.formatted(idPrecalculo);

        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-fx-usd-bob-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.moneda").value("USD"))
                .andExpect(jsonPath("$.monedaDestino").value("BOB"))
                .andExpect(jsonPath("$.tipoCambio").value(6.86))
                .andExpect(jsonPath("$.montoAcreditar").value(686.00))
                .andExpect(jsonPath("$.saldoOrigenPosterior").value(3400.00));

        // Verificar que la cuenta destino en BOB incrementó exactamente en 686.00 (12000 + 686 = 12686)
        mockMvc.perform(get("/api/v1/cuentas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].numeroCuenta").value("1001-0002-0001"))
                .andExpect(jsonPath("$[0].saldoDisponible").value(12686.00));
    }

    @Test
    @DisplayName("Debe devolver 422 cuando Idempotency-Key tiene formato inválido o muy corto")
    void debeDevolver422ConClaveIdempotenciaFormatoInvalido() throws Exception {
        String cuerpo = """
                {
                  "idPrecalculo": "cualquier-id",
                  "codigoOtp": "123456"
                }
                """;

        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigoError").value("CLAVE_IDEMPOTENCIA_INVALIDA"));
    }

    @Test
    @DisplayName("Recuperación idempotente tras timeout transitorio (monto 9997): 1er intento 504 -> reintento misma clave 200 OK")
    void debeRecuperarseTrasTimeoutTransitorioConMismaIdempotencyKey() throws Exception {
        String cuerpoPrecalculo = """
                {
                  "cuentaOrigen": "1001-0001-0001",
                  "cuentaDestino": "1001-0002-0001",
                  "monto": 9997.00,
                  "moneda": "BOB",
                  "glosa": "Prueba recuperación idempotente 9997"
                }
                """;

        MvcResult resultadoPrecalculo = mockMvc.perform(post("/api/v1/transferencias/precalculo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoPrecalculo))
                .andExpect(status().isOk())
                .andReturn();

        String idPrecalculo = objectMapper.readTree(resultadoPrecalculo.getResponse().getContentAsString())
                .get("idPrecalculo").asText();

        String cuerpoConfirmacion = """
                {
                  "idPrecalculo": "%s",
                  "codigoOtp": "123456"
                }
                """.formatted(idPrecalculo);

        // 1er intento -> 504 Timeout (libera reserva EN_PROCESO sin debitar)
        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-recup-9997")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.codigoError").value("TIMEOUT_CORE_BST"));

        // 2do intento con la MISMA clave -> 200 OK y debita una sola vez (25000 - 9997 - 5 = 14998)
        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-recup-9997")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Key", "idem-recup-9997"))
                .andExpect(header().string("X-Reintento-Idempotente", "false"))
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.saldoOrigenPosterior").value(14998.00));

        // 3er intento (doble envío tras éxito) -> 200 OK idempotente sin volver a debitar
        mockMvc.perform(post("/api/v1/transferencias/confirmacion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-demo-cli-001")
                        .header("Idempotency-Key", "idem-recup-9997")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConfirmacion))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Reintento-Idempotente", "true"))
                .andExpect(jsonPath("$.reintentoIdempotente").value(true))
                .andExpect(jsonPath("$.saldoOrigenPosterior").value(14998.00));
    }

    @Test
    @DisplayName("La especificación OpenAPI (/v3/api-docs) debe estar disponible sin autenticación")
    void debeExponerEspecificacionOpenApiSinAutenticacion() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("BST - API de Transferencias Internas"));
    }
}
