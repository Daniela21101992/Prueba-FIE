# Diseño Técnico, Contratos API y Decisiones de Arquitectura — Transferencias Internas BST

## 1. Contratos REST (OpenAPI / JSON)

Todos los endpoints bajo `/api/v1/**` exigen autenticación mediante `Authorization: Bearer <JWT>` y devuelven trazabilidad en el encabezado `X-Id-Correlacion`.

### 1.1 Precálculo de Transferencia Interna
- **Método y ruta**: `POST /api/v1/transferencias/precalculo`
- **Propósito**: Validar cuenta origen/destino, titularidad, moneda, límites y saldo disponible; calcular comisión y emitir un `idPrecalculo` válido por 5 minutos para la pantalla de confirmación.

#### Ejemplo Request (`application/json`)
```json
{
  "cuentaOrigen": "1001-0001-0001",
  "cuentaDestino": "1001-0002-0001",
  "monto": 1500.00,
  "moneda": "BOB",
  "glosa": "Pago de alquiler marzo"
}
```

#### Ejemplo Response (`200 OK`)
```json
{
  "idPrecalculo": "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f",
  "cuentaOrigen": "1001-0001-0001",
  "cuentaDestino": "1001-0002-0001",
  "nombreTitularDestino": "María López Quispe",
  "monto": 1500.00,
  "comision": 0.00,
  "totalDebitar": 1500.00,
  "moneda": "BOB",
  "glosa": "Pago de alquiler marzo",
  "saldoDisponibleAntes": 25000.00,
  "saldoProyectadoDespues": 23500.00,
  "creadoEn": "2026-12-17T14:40:00Z",
  "expiraEn": "2026-12-17T14:45:00Z",
  "estado": "PENDIENTE"
}
```

---

### 1.2 Confirmación de Transferencia Interna
- **Método y ruta**: `POST /api/v1/transferencias/confirmacion`
- **Encabezados obligatorios**:
  - `Authorization: Bearer <token>`
  - `Idempotency-Key: <uuid-unico-por-operacion>`
- **Propósito**: Validar idempotencia, vigencia y propiedad del `idPrecalculo`, segundo factor OTP, re-validar saldo/límites, invocar de forma síncrona al Core BST y emitir el comprobante.

#### Ejemplo Request (`application/json`)
```json
{
  "idPrecalculo": "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f",
  "codigoOtp": "123456"
}
```

#### Ejemplo Response (`200 OK`)
```json
{
  "idTransferencia": "4a8b1c2d-9f11-4e7a-a123-7b6c5d4e3f2a",
  "numeroComprobante": "BST-20261217-4A8B1C",
  "idPrecalculo": "9e7c2b7e-4b3a-4c87-9f64-1a2b3c4d5e6f",
  "estado": "COMPLETADA",
  "cuentaOrigen": "1001-0001-0001",
  "cuentaDestino": "1001-0002-0001",
  "nombreTitularDestino": "María López Quispe",
  "monto": 1500.00,
  "comision": 0.00,
  "totalDebitar": 1500.00,
  "moneda": "BOB",
  "glosa": "Pago de alquiler marzo",
  "ejecutadoEn": "2026-12-17T14:41:10Z",
  "saldoOrigenPosterior": 23500.00,
  "reintentoIdempotente": false
}
```

---

### 1.3 Catálogo de Códigos HTTP y de Negocio

| HTTP | `codigoError` | Escenario |
| :---: | :--- | :--- |
| `400` | `ERROR_VALIDACION` / `ENCABEZADO_OBLIGATORIO_FALTANTE` / `CUERPO_SOLICITUD_INVALIDO` | Formato de cuenta inválido, monto ≤ 0, glosa corta o falta `Idempotency-Key`. |
| `401` | `TOKEN_REQUERIDO` / `TOKEN_INVALIDO` | Token Bearer ausente, mal formado o expirado. |
| `403` | `CUENTA_NO_PERTENECE_AL_CLIENTE` / `PRECALCULO_NO_PERTENECE_AL_CLIENTE` | El cliente intenta operar con una cuenta o precálculo de otro titular. |
| `404` | `CUENTA_ORIGEN_NO_ENCONTRADA` / `CUENTA_DESTINO_NO_ENCONTRADA` / `PRECALCULO_NO_ENCONTRADO` | Recurso inexistente en BST. |
| `409` | `SALDO_INSUFICIENTE` / `CONFLICTO_CLAVE_IDEMPOTENCIA` / `PRECALCULO_YA_CONFIRMADO` | Saldo insuficiente (incluyendo comisión), clave de idempotencia usada en otro precálculo o doble confirmación. |
| `422` | `CUENTA_ORIGEN_INACTIVA` / `CUENTA_DESTINO_INACTIVA` / `MONEDA_INCOMPATIBLE` / `TRANSFERENCIA_MISMA_CUENTA` / `LIMITE_DIARIO_EXCEDIDO` / `PRECALCULO_EXPIRADO` / `OTP_INVALIDO` | Violación de reglas de negocio bancarias o expiración del precálculo. |
| `500` | `ERROR_CONEXION_CORE_BST` / `ERROR_INTERNO` | Error técnico inesperado en Core BST (simulado con monto `9998.00`). |
| `504` | `TIMEOUT_CORE_BST` | Timeout al comunicarse con Core BST (simulado con monto `9999.00`); no debita saldos y permite reintento seguro con la misma `Idempotency-Key`. |

---

### 1.4 Reglas de Seguridad
1. **Autenticación JWT / Bearer**: Validada en filtro HTTP antes de llegar a los controladores (`FiltroSeguridadSimulada`; en producción, validación contra IdP OAuth2/OIDC del banco).
2. **Autorización basada en titularidad**: El servidor nunca confía en un `clienteId` enviado en el body; extrae el titular del token y verifica que `cuentaOrigen` y `idPrecalculo` pertenezcan al cliente autenticado.
3. **Segundo factor (OTP)**: La confirmación exige un código OTP de 6 dígitos validado en servidor antes de invocar al Core BST.
4. **Idempotencia y trazabilidad**: `Idempotency-Key` obligatorio en `/confirmacion` + `X-Id-Correlacion` en logs y respuestas de error sin exponer stacktraces.

---

## 2. Decisiones Técnicas, Alternativas Descartadas y Supuestos

### 2.1 Decisiones Técnicas (3)
1. **Arquitectura Onion (`dominio` → `aplicacion` → `infraestructura`)**:
   - *Justificación*: Aísla las reglas bancarias (`ValidadorTransferencia`, `ServicioDominioTransferencia`) y el contrato hacia el Core (`PuertoCoreBst`) de Spring Boot, REST y la base de datos. Permite pruebas unitarias instantáneas y cambiar la persistencia o el conector BST sin modificar el dominio.
2. **Patrón de Idempotencia con encabezado `Idempotency-Key` + flujo en 2 fases (`precalculo` / `confirmacion`)**:
   - *Justificación*: Separa la validación/cotización de la ejecución monetaria y protege contra dobles débitos ante reintentos por timeout o doble clic del usuario.
3. **Persistencia simulada thread-safe con `ConcurrentHashMap` + adaptador de fallo controlado (`ClienteCoreBstSimulado`)**:
   - *Justificación*: Permite levantar el servicio sin dependencias externas en 5 segundos para la defensa, garantizando consistencia en memoria y demostrando explícitamente el manejo de fallos `504` (`monto = 9999.00`) y `500` (`monto = 9998.00`).

### 2.2 Alternativas Descartadas (2)
1. **Comunicación asíncrona mediante colas (Kafka/RabbitMQ) para el precálculo y la confirmación**:
   - *Motivo de descarte*: El usuario en banca móvil/web necesita ver inmediatamente el titular destino, la comisión y el comprobante final. Una arquitectura asíncrona añadiría complejidad de polling/WebSockets y consistencia eventual innecesaria para transferencias internas dentro del mismo core.
2. **Colocar validaciones bancarias directamente en controladores REST o entidades JPA**:
   - *Motivo de descarte*: Acopla las reglas críticas de negocio a la capa HTTP/ORM, dificulta reutilizar las validaciones desde otros canales (móvil, agencia, API partners) y encarece las pruebas unitarias.

### 2.3 Supuestos Clave (de ser falsos, modificarían la solución)
1. **El Core BST expone una operación síncrona con transacción ACID** para débito/crédito interno. *Si fuera asíncrono o no atómico*, sería necesario introducir una máquina de estados (`PENDIENTE_CORE`, `COMPENSADA`), patrón Outbox y conciliación automática.
2. **Las transferencias internas se ejecutan únicamente entre cuentas de la misma moneda (`BOB` o `USD`)**. *Si se requiriera conversión multimoneda*, habría que integrar un servicio de tipo de cambio con bloqueo de tasa durante el TTL del `idPrecalculo`.
3. **La emisión y verificación real del JWT y OTP la provee un proveedor corporativo de identidad (IAM/MFA)**. *Si este microservicio debiera emitir/gestionar OTPs*, se requeriría almacenamiento temporal con TTL, límite de intentos fallidos y envío por SMS/push.
4. **En producción la persistencia simulada se reemplaza por BD relacional con índice único `(id_usuario, clave_idempotencia)` y bloqueo pesimista (`SELECT ... FOR UPDATE`)** en cuentas para soportar múltiples réplicas detrás de un balanceador.

