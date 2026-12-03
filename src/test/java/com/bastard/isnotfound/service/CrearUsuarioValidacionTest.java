package com.bastard.isnotfound.service;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.bastard.isnotfound.controller.seguridad.UsuarioController;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.exception.GlobalExceptionHandler;
import com.bastard.isnotfound.service.seguridad.UsuarioService;

class CrearUsuarioValidacionTest {

    private MockMvc mockMvc;
    private UsuarioService usuarioService;
    private LocalValidatorFactoryBean validator;

    @BeforeEach
    void preparar() {

        usuarioService = mock(UsuarioService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new UsuarioController(usuarioService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void limpiar() {
        validator.close();
    }

    // JSON correcto que utilizaremos como referencia
    static String jsonValido() {
        return """
                {
                  "sucursalId": "550e8400-e29b-41d4-a716-446655440000",
                  "nombre": "Ana",
                  "apellido": "Perez",
                  "correo": "ana@empresa.com",
                  "passwordPlana": "Clave123",
                  "rolId": "550e8400-e29b-41d4-a716-446655440001"
                }
                """;
    }

    // Casos de datos inválidos
    static Stream<Arguments> datosInvalidos() {

        String json = jsonValido();

        return Stream.of(

                Arguments.of(
                        "nombre",
                        json.replace("\"nombre\": \"Ana\"",
                                "\"nombre\": \"\"")),

                Arguments.of(
                        "apellido",
                        json.replace("\"apellido\": \"Perez\"",
                                "\"apellido\": \"\"")),

                Arguments.of(
                        "correo",
                        json.replace("\"ana@empresa.com\"",
                                "\"\"")),

                Arguments.of(
                        "correo",
                        json.replace("\"ana@empresa.com\"",
                                "\"correo-invalido\"")),

                Arguments.of(
                        "correo",
                        json.replace("\"ana@empresa.com\"",
                                "null")),

                Arguments.of(
                        "passwordPlana",
                        json.replace("\"Clave123\"",
                                "\"\"")),


                Arguments.of(
                        "rolId",
                        json.replace(
                                "\"550e8400-e29b-41d4-a716-446655440001\"",
                                "null")));
    }

    @ParameterizedTest
    @MethodSource("datosInvalidos")
    void debeRechazarCamposInvalidos(
            String campo,
            String json) throws Exception {

        mockMvc.perform(
                post("/api/usuario/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value(startsWith(campo + ":")));

        verify(usuarioService, never())
                .registrarUsuario(any());
    }

    @Test
    void debeAceptarSolicitudValida() throws Exception {

        mockMvc.perform(
                post("/api/usuario/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonValido()))
                .andExpect(status().isCreated());

        verify(usuarioService)
                .registrarUsuario(any(CrearUsuarioRequest.class));
    }

    @Test
    void debeAceptarSucursalOmitida() throws Exception {
        mockMvc.perform(post("/api/usuario/registrar").contentType(MediaType.APPLICATION_JSON)
                .content(jsonValido().replace("\"550e8400-e29b-41d4-a716-446655440000\"", "null")))
                .andExpect(status().isCreated());
        verify(usuarioService).registrarUsuario(any(CrearUsuarioRequest.class));
    }

    @Test
    void debeRechazarUUIDMalFormado() throws Exception {

        String json = jsonValido().replace(
                "550e8400-e29b-41d4-a716-446655440000",
                "uuid-invalido");

        mockMvc.perform(
                post("/api/usuario/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "El cuerpo de la solicitud contiene datos inválidos o tiene un formato incorrecto"));

        verify(usuarioService, never())
                .registrarUsuario(any());
    }

    @Test
    void debeRechazarJsonMalFormado() throws Exception {

        String json = "{ \"nombre\": ";

        mockMvc.perform(
                post("/api/usuario/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "El cuerpo de la solicitud contiene datos inválidos o tiene un formato incorrecto"));

        verify(usuarioService, never())
                .registrarUsuario(any());
    }
}
