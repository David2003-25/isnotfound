package com.bastard.isnotfound.security;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.service.seguridad.AuthService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final AuthService authService;
    private final SecurityErrorHandler errorHandler;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(method) && "/api/auth/login".equals(path)) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) && "/actuator/health".equals(path)) {
            return true;
        }
        return ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method))
                && (path.startsWith("/storage/productos/") || path.startsWith("/storage/logo/"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String authorization = request.getHeader("Authorization");

        if (authorization == null || !authorization.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token = authorization.substring(7);
        SesionAutenticada sesionAutenticada;

        try {
            sesionAutenticada = authService.validarToken(token);
        } catch (AuthenticationException e) {
            SecurityContextHolder.clearContext();

            errorHandler.responder(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "No autenticado");
            return;
        }

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                sesionAutenticada,
                null,
                sesionAutenticada.autoridades());

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();

        contexto.setAuthentication(authentication);

        SecurityContextHolder.setContext(contexto);

        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
