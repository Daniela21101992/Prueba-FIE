package com.banco.bst.transferencias.infraestructura.configuracion;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracionOpenApi {

    public static final String ESQUEMA_AUTENTICACION_BEARER = "autenticacionBearer";

    @Bean
    public OpenAPI especificacionOpenApiBst() {
        return new OpenAPI()
                .info(new Info()
                        .title("BST - API de Transferencias Internas")
                        .version("1.0.0")
                        .description("""
                                Backend de transferencias internas en BST diseñado bajo **Arquitectura Onion** (`dominio` -> `aplicacion` -> `infraestructura`).

                                ### Reglas de seguridad
                                1. **Autenticación JWT / Bearer**: Todos los endpoints `/api/**` exigen `Authorization: Bearer <token>`.
                                2. **Titularidad de cuenta origen**: El usuario autenticado solo puede debitar cuentas de su propiedad (`403 CUENTA_NO_PERTENECE_AL_CLIENTE`).
                                3. **Segundo factor (OTP)**: La confirmación exige `codigoOtp` de 6 dígitos (`123456` en entorno demo).
                                4. **Idempotencia**: La confirmación exige el encabezado `Idempotency-Key` para prevenir dobles débitos.

                                ### Tokens de demostración (Authorize)
                                Haga clic en **Authorize** e ingrese (sin escribir `Bearer`):
                                - `token-demo-cli-001` -> Cliente **CLI-001** (Juan Pérez Mamani) — Cuentas: `1001-0001-0001` (25,000 BOB), `1001-0001-0002` (4,500 BOB), `1001-0001-0003` (3,500 USD)
                                - `token-demo-cli-002` -> Cliente **CLI-002** (María López Quispe) — Cuentas: `1001-0002-0001` (12,000 BOB), `1001-0002-0002` (1,800 USD)
                                - `token-demo-cli-003` -> Cliente **CLI-003** (Carlos Rojas Torrez) — Cuenta bloqueada: `1001-0003-0001` (BOB)

                                ### Simulación de fallos controlados (Core BST)
                                - **Monto `9999.00`** al confirmar -> Simula **Timeout con Core BST (`504 Gateway Timeout`, `TIMEOUT_CORE_BST`)** sin alterar saldos.
                                - **Monto `9998.00`** al confirmar -> Simula **Error técnico del Core BST (`500 Internal Server Error`, `ERROR_CONEXION_CORE_BST`)** sin alterar saldos.

                                ### Flujo recomendado de prueba
                                1. `GET /api/v1/cuentas` para revisar saldos disponibles.
                                2. `POST /api/v1/transferencias/precalculo` para validar reglas, comisión y obtener `idPrecalculo`.
                                3. `POST /api/v1/transferencias/confirmacion` enviando `Idempotency-Key`, `idPrecalculo` y `codigoOtp = "123456"`.
                                """)
                        .contact(new Contact()
                                .name("Equipo de Desarrollo BST")
                                .email("desarrollo-bst@banco.example.com")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_AUTENTICACION_BEARER))
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_AUTENTICACION_BEARER, new SecurityScheme()
                                .name(ESQUEMA_AUTENTICACION_BEARER)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT / TokenDemo")
                                .description("Ingrese un token demo, por ejemplo: token-demo-cli-001")));
    }
}
