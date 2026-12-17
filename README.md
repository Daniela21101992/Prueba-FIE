# BST - API de Transferencias Internas (Arquitectura Onion)

Proyecto en **Java 17 + Spring Boot 3.3.5 + Swagger/OpenAPI 3** bajo **Arquitectura Onion** con toda la terminología en **español** para el reto técnico *Analista de Desarrollo I — Transferencias Internas en BST*.

> Ver documento completo de contratos REST, decisiones técnicas, alternativas descartadas y supuestos en [docs/DISENO_TECNICO_Y_CONTRATOS.md](docs/DISENO_TECNICO_Y_CONTRATOS.md).

---

## 1. Arquitectura Onion implementada

```text
com.banco.bst.transferencias
├── dominio                        # Núcleo puro (0 dependencias de Spring)
│   ├── modelo                     # Cuenta, Dinero, PrecalculoTransferencia, Transferencia
│   ├── validador                  # ValidadorTransferencia (titularidad, cuentas activas, moneda, límites, saldo)
│   ├── servicio                   # ServicioDominioTransferencia (orquestación de validaciones y comisiones)
│   ├── puerto                     # PuertoCoreBst (contrato hacia el Core BST)
│   ├── repositorio                # RepositorioCuenta, RepositorioPrecalculo, RepositorioTransferencia
│   └── excepcion                  # Excepciones tipadas (403, 404, 409, 422, 500, 504)
├── aplicacion                     # Casos de uso (solo depende de dominio)
│   ├── dto                        # Comandos y Resultados (Java records)
│   ├── puerto                     # Interfaces de casos de uso
│   └── servicio                   # ServicioPrecalcularTransferencia, ServicioConfirmarTransferencia, ServicioConsultarTransferencia
└── infraestructura                # Adaptadores externos (Spring Boot, REST, Swagger, Core BST, Persistencia)
    ├── configuracion              # ConfiguracionBeans, ConfiguracionOpenApi, FiltroSeguridadSimulada
    ├── integracion                # ClienteCoreBstSimulado (fallo controlado: 9999 -> 504, 9998 -> 500)
    ├── persistencia               # Repositorios thread-safe en memoria (ConcurrentHashMap) con cuentas ficticias
    └── web                        # ControladorTransferencias, ControladorCuentas, DTOs y ManejadorGlobalExcepciones
```

---

## 2. Ejecución local y pruebas

```bash
mvn clean test
mvn spring-boot:run
```

- **Swagger UI**: `http://127.0.0.1:8080/swagger-ui/index.html`
- **OpenAPI JSON**: `http://127.0.0.1:8080/v3/api-docs`

### Suite de pruebas automatizadas (JUnit 5 + Mockito + MockMvc)
1. `ServicioDominioTransferenciaTest`: pruebas unitarias puras del dominio y `ValidadorTransferencia`.
2. `ServicioTransferenciaMockitoTest`: pruebas con **JUnit 5 + Mockito** (`@ExtendWith(MockitoExtension.class)`, `@Mock`, `verify`) cubriendo camino feliz, saldo insuficiente (`409`), cuenta inexistente (`404`), error interno (`500`), timeout Core BST (`504`) e idempotencia.
3. `ServicioConfirmarTransferenciaTest`: pruebas de casos de uso con reloj determinista (`Clock.fixed`), expiración de precálculo, OTP y fallo controlado con monto `9999.00`.
4. `ControladorTransferenciasIntegracionTest`: pruebas end-to-end HTTP con `MockMvc` (`200`, `400`, `401`, `403`, `404`, `409`, `500`, `504` y `/v3/api-docs`).

---

## 3. Endpoints, tokens demo y fallo controlado

| Método | Ruta | Propósito |
| :--- | :--- | :--- |
| `POST` | `/api/v1/transferencias/precalculo` | Valida reglas, calcula comisión y retorna `idPrecalculo` (`200 OK`) |
| `POST` | `/api/v1/transferencias/confirmacion` | Confirma con `Idempotency-Key` y `codigoOtp` (`200 OK`) |
| `GET` | `/api/v1/transferencias/{idTransferencia}` | Consulta el comprobante persistido |
| `GET` | `/api/v1/cuentas` | Lista las cuentas y saldos del cliente autenticado |

### Autenticación en Swagger (`Authorize`)
- `token-demo-cli-001` → `CLI-001` (`1001-0001-0001` 25,000 BOB, `1001-0001-0002` 4,500 BOB, `1001-0001-0003` 3,500 USD)
- `token-demo-cli-002` → `CLI-002` (`1001-0002-0001` 12,000 BOB, `1001-0002-0002` 1,800 USD)
- `token-demo-cli-003` → `CLI-003` (`1001-0003-0001` 8,000 BOB — `BLOQUEADA`)
- **OTP válido**: `123456`

### Simulación de fallos controlados con Core BST
- Enviar **`monto: 9999.00`** en `/precalculo` y luego confirmar en `/confirmacion` → devuelve **`504 Gateway Timeout` (`TIMEOUT_CORE_BST`)** sin alterar los saldos.
- Enviar **`monto: 9998.00`** en `/precalculo` y luego confirmar en `/confirmacion` → devuelve **`500 Internal Server Error` (`ERROR_CONEXION_CORE_BST`)** sin alterar los saldos.

---

## 4. Ejemplos de prueba con `curl`

Con el servicio levantado (`mvn spring-boot:run`), puedes probar el flujo completo desde la terminal:

### 4.1 Listar cuentas del cliente autenticado (`200 OK`)
```bash
curl -s http://127.0.0.1:8080/api/v1/cuentas \
  -H "Authorization: Bearer token-demo-cli-001"
```

### 4.2 Precalcular transferencia interna (`200 OK`)
```bash
curl -s -X POST http://127.0.0.1:8080/api/v1/transferencias/precalculo \
  -H "Authorization: Bearer token-demo-cli-001" \
  -H "Content-Type: application/json" \
  -d '{
    "cuentaOrigen": "1001-0001-0001",
    "cuentaDestino": "1001-0002-0001",
    "monto": 1500.00,
    "moneda": "BOB",
    "glosa": "Pago de alquiler marzo"
  }'
```
Copia el valor de `idPrecalculo` retornado en la respuesta y úsalo en el siguiente paso.

### 4.3 Confirmar transferencia con `Idempotency-Key` y OTP (`200 OK`)
```bash
curl -s -X POST http://127.0.0.1:8080/api/v1/transferencias/confirmacion \
  -H "Authorization: Bearer token-demo-cli-001" \
  -H "Idempotency-Key: idem-demo-0001" \
  -H "Content-Type: application/json" \
  -d '{
    "idPrecalculo": "<ID_PRECALCULO>",
    "codigoOtp": "123456"
  }'
```

### 4.4 Probar reintento idempotente (misma `Idempotency-Key`, sin doble débito)
Ejecuta exactamente la misma llamada del paso `4.3`: devolverá `200 OK` con el mismo `idTransferencia`, `"reintentoIdempotente": true` y sin volver a debitar la cuenta.

### 4.5 Consultar comprobante de transferencia (`200 OK`)
```bash
curl -s http://127.0.0.1:8080/api/v1/transferencias/<ID_TRANSFERENCIA> \
  -H "Authorization: Bearer token-demo-cli-001"
```

### 4.6 Simular fallo controlado con Core BST (`504 Gateway Timeout` con monto `9999.00`)
```bash
# 1) Precalcular con monto 9999.00 (o 9998.00 para simular 500 Internal Server Error)
curl -s -X POST http://127.0.0.1:8080/api/v1/transferencias/precalculo \
  -H "Authorization: Bearer token-demo-cli-001" \
  -H "Content-Type: application/json" \
  -d '{
    "cuentaOrigen": "1001-0001-0001",
    "cuentaDestino": "1001-0002-0001",
    "monto": 9999.00,
    "moneda": "BOB",
    "glosa": "Prueba timeout controlado Core BST"
  }'

# 2) Confirmar el idPrecalculo obtenido -> retorna 504 TIMEOUT_CORE_BST sin alterar saldos
curl -i -X POST http://127.0.0.1:8080/api/v1/transferencias/confirmacion \
  -H "Authorization: Bearer token-demo-cli-001" \
  -H "Idempotency-Key: idem-timeout-9999" \
  -H "Content-Type: application/json" \
  -d '{
    "idPrecalculo": "<ID_PRECALCULO_9999>",
    "codigoOtp": "123456"
  }'
```

### 4.7 Otros escenarios de error (seguridad y reglas de negocio)
```bash
# 401 Unauthorized (sin token Bearer)
curl -i http://127.0.0.1:8080/api/v1/cuentas

# 409 Conflict (saldo insuficiente: la cuenta 1001-0001-0002 tiene 4,500 BOB)
curl -i -X POST http://127.0.0.1:8080/api/v1/transferencias/precalculo \
  -H "Authorization: Bearer token-demo-cli-001" \
  -H "Content-Type: application/json" \
  -d '{
    "cuentaOrigen": "1001-0001-0002",
    "cuentaDestino": "1001-0002-0001",
    "monto": 5000.00,
    "moneda": "BOB",
    "glosa": "Prueba saldo insuficiente"
  }'
```
