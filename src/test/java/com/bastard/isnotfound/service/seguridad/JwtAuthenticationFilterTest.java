package com.bastard.isnotfound.service.seguridad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.security.JwtAuthenticationFilter;
import com.bastard.isnotfound.security.SecurityErrorHandler;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

public class JwtAuthenticationFilterTest {
        @Test
        void debeAutenticarPeticionConTokenValido() throws Exception {

                // 1. Datos simulados
                UUID idUsuario = UUID.randomUUID();
                String jti = UUID.randomUUID().toString();
                String token = "token-de-prueba";

                // 2. Simulamos AuthService
                AuthService authService = mock(AuthService.class);
                SecurityErrorHandler errorHandler = new SecurityErrorHandler(new ObjectMapper());

                SesionAutenticada sesion = new SesionAutenticada(
                                idUsuario,
                                jti,
                                List.of(new SimpleGrantedAuthority("VENTAS")));

                when(authService.validarToken(token))
                                .thenReturn(sesion);

                // 3. Preparamos la petición HTTP
                MockHttpServletRequest request = new MockHttpServletRequest();

                request.addHeader(
                                "Authorization",
                                "Bearer " + token);

                MockHttpServletResponse response = new MockHttpServletResponse();

                // 4. Simulamos la cadena de filtros
                FilterChain filterChain = mock(FilterChain.class);

                doAnswer(invocation -> {

                        Authentication authentication = SecurityContextHolder.getContext()
                                        .getAuthentication();

                        assertNotNull(authentication);

                        assertEquals(
                                        idUsuario,
                                        ((SesionAutenticada) authentication.getPrincipal())
                                                        .idUsuario());

                        assertTrue(
                                        authentication.getAuthorities().stream()
                                                        .anyMatch(authority -> authority.getAuthority()
                                                                        .equals("VENTAS")));

                        return null;

                }).when(filterChain).doFilter(request, response);

                // 5. Ejecutamos el filtro
                JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(authService, errorHandler);

                filtro.doFilter(request, response, filterChain);

                // 6. Comprobamos que continuó la petición
                verify(filterChain).doFilter(request, response);

                // 7. Comprobamos la limpieza del contexto
                assertNull(
                                SecurityContextHolder.getContext()
                                                .getAuthentication());
        }

        @Test
        void debeContinuarSinToken() throws Exception {

                // 1. Simulamos AuthService
                AuthService authService = mock(AuthService.class);
                SecurityErrorHandler errorHandler = new SecurityErrorHandler(new ObjectMapper());

                // 2. Creamos una petición sin Authorization
                MockHttpServletRequest request = new MockHttpServletRequest();

                MockHttpServletResponse response = new MockHttpServletResponse();

                // 3. Simulamos la cadena de filtros
                FilterChain filterChain = mock(FilterChain.class);

                // 4. Creamos y ejecutamos nuestro filtro
                JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(authService, errorHandler);

                filtro.doFilter(request, response, filterChain);

                // 5. Verificamos que la petición continuó
                verify(filterChain).doFilter(request, response);

                // 6. Verificamos que no se llamó a AuthService
                verifyNoInteractions(authService);
        }

        @Test
        void debeRechazarPeticionConTokenInvalido() throws Exception {

                // 1. Simulamos AuthService
                AuthService authService = mock(AuthService.class);
                SecurityErrorHandler errorHandler = new SecurityErrorHandler(new ObjectMapper());

                String token = "token-invalido";

                when(authService.validarToken(token))
                                .thenThrow(
                                                new BadCredentialsException("Token invalido"));

                // 2. Preparamos la petición HTTP
                MockHttpServletRequest request = new MockHttpServletRequest();

                request.addHeader(
                                "Authorization",
                                "Bearer " + token);

                MockHttpServletResponse response = new MockHttpServletResponse();

                FilterChain filterChain = mock(FilterChain.class);

                // 3. Ejecutamos el filtro
                JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(authService, errorHandler);

                filtro.doFilter(request, response, filterChain);

                // 4. Comprobamos la respuesta HTTP
                assertEquals(
                                HttpServletResponse.SC_UNAUTHORIZED,
                                response.getStatus());
                var json = new ObjectMapper()
                                .readTree(response.getContentAsString());

                assertEquals(401, json.get("status").asInt());
                assertEquals("No autenticado", json.get("message").asText());

                // 5. Comprobamos que la petición no continuó
                verifyNoInteractions(filterChain);

                // 6. Comprobamos que no quedó autenticación
                assertNull(
                                SecurityContextHolder.getContext()
                                                .getAuthentication());
        }
}
