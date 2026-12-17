package com.banco.bst.transferencias.infraestructura.web.controlador;

import com.banco.bst.transferencias.aplicacion.puerto.CasoUsoConsultarTransferencia;
import com.banco.bst.transferencias.infraestructura.configuracion.ConfiguracionOpenApi;
import com.banco.bst.transferencias.infraestructura.configuracion.FiltroSeguridadSimulada;
import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaCuenta;
import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaErrorApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cuentas")
@Tag(name = "Cuentas", description = "Consulta de cuentas bancarias del cliente autenticado (datos ficticios para pruebas)")
@SecurityRequirement(name = ConfiguracionOpenApi.ESQUEMA_AUTENTICACION_BEARER)
public class ControladorCuentas {

    private final CasoUsoConsultarTransferencia casoUsoConsultar;

    public ControladorCuentas(CasoUsoConsultarTransferencia casoUsoConsultar) {
        this.casoUsoConsultar = casoUsoConsultar;
    }

    @GetMapping
    @Operation(
            summary = "Listar cuentas del cliente autenticado",
            description = "Retorna las cuentas bancarias propias del cliente autenticado con sus saldos actualizados."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de cuentas recuperado exitosamente"),
            @ApiResponse(responseCode = "401", description = "Token de autenticación ausente o inválido",
                    content = @Content(schema = @Schema(implementation = RespuestaErrorApi.class)))
    })
    public ResponseEntity<List<RespuestaCuenta>> listarCuentasPropias(HttpServletRequest solicitudHttp) {
        String idUsuarioAutenticado = (String) solicitudHttp.getAttribute(
                FiltroSeguridadSimulada.ATRIBUTO_USUARIO_AUTENTICADO
        );
        List<RespuestaCuenta> cuentas = casoUsoConsultar.listarCuentasPropias(idUsuarioAutenticado).stream()
                .map(c -> new RespuestaCuenta(
                        c.numeroCuenta(),
                        c.idTitular(),
                        c.nombreTitular(),
                        c.moneda(),
                        c.saldoDisponible(),
                        c.estado()
                ))
                .toList();
        return ResponseEntity.ok(cuentas);
    }
}

