package com.banco.bst.transferencias.infraestructura.configuracion;

import com.banco.bst.transferencias.infraestructura.web.dto.RespuestaErrorApi;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Filtro ligero de seguridad para simular validación de token Bearer (JWT) en rutas /api/**
 * y propagar X-Id-Correlacion en todas las respuestas.
 */
@Component
public class FiltroSeguridadSimulada extends OncePerRequestFilter {

    public static final String ATRIBUTO_USUARIO_AUTENTICADO = "BST_ID_USUARIO_AUTENTICADO";
    public static final String ENCABEZADO_ID_CORRELACION = "X-Id-Correlacion";
    public static final String ATRIBUTO_ID_CORRELACION = "BST_ID_CORRELACION";

    private static final Map<String, String> TOKENS_DEMO = Map.of(
            "token-demo-cli-001", "CLI-001",
            "token-demo-cli-002", "CLI-002",
            "token-demo-cli-003", "CLI-003"
    );

    private final ObjectMapper objectMapper;

    public FiltroSeguridadSimulada(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        return !ruta.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String idCorrelacion = request.getHeader(ENCABEZADO_ID_CORRELACION);
        if (idCorrelacion == null || idCorrelacion.isBlank()) {
            idCorrelacion = UUID.randomUUID().toString();
        }
        request.setAttribute(ATRIBUTO_ID_CORRELACION, idCorrelacion);
        response.setHeader(ENCABEZADO_ID_CORRELACION, idCorrelacion);

        String encabezadoAuth = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (encabezadoAuth == null || !encabezadoAuth.startsWith("Bearer ")) {
            responderNoAutorizado(
                    request,
                    response,
                    idCorrelacion,
                    "TOKEN_REQUERIDO",
                    "Se requiere el encabezado Authorization con formato 'Bearer <token>'."
            );
            return;
        }

        String token = encabezadoAuth.substring("Bearer ".length()).trim();
        String idUsuario = TOKENS_DEMO.get(token);
        if (idUsuario == null) {
            responderNoAutorizado(
                    request,
                    response,
                    idCorrelacion,
                    "TOKEN_INVALIDO",
                    "El token de autenticación es inválido o ha expirado."
            );
            return;
        }

        request.setAttribute(ATRIBUTO_USUARIO_AUTENTICADO, idUsuario);
        filterChain.doFilter(request, response);
    }

    private void responderNoAutorizado(
            HttpServletRequest request,
            HttpServletResponse response,
            String idCorrelacion,
            String codigoError,
            String mensaje
    ) throws IOException {
        RespuestaErrorApi error = new RespuestaErrorApi(
                Instant.now(),
                HttpStatus.UNAUTHORIZED.value(),
                codigoError,
                mensaje,
                request.getRequestURI(),
                idCorrelacion,
                List.of()
        );
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), error);
    }
}

