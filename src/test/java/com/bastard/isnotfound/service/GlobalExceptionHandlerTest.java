package com.bastard.isnotfound.service;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.bastard.isnotfound.controller.seguridad.UsuarioController;
import com.bastard.isnotfound.exception.GlobalExceptionHandler;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.service.seguridad.UsuarioService;

class GlobalExceptionHandlerTest {

    @Test
    void debeResponder409CuandoExisteRecursoDuplicado()
            throws Exception {

        // 1. Simulamos el servicio
        UsuarioService usuarioService = mock(UsuarioService.class);

        when(usuarioService.listarTodos())
                .thenThrow(
                        new RecursoDuplicadoException(
                                "Correo ya registrado en el sistema"));

        // 2. Construimos el controlador
        UsuarioController controller = new UsuarioController(usuarioService);

        // 3. Configuramos MockMvc
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        // 4. Ejecutamos la petición
        mockMvc.perform(
                get("/api/usuario/listarTodo"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Correo ya registrado en el sistema"));
    }

    @Test
    void debeResponder404CuandoUsuarioNoExiste()
            throws Exception {

        // 1. Simulamos el servicio
        UsuarioService usuarioService = mock(UsuarioService.class);

        UUID idUsuario = UUID.randomUUID();

        when(usuarioService.obtenerPorId(idUsuario))
                .thenThrow(
                        new RecursoNoEncontradoException(
                                "Usuario no encontrado"));

        // 2. Construimos el controlador
        UsuarioController controller = new UsuarioController(usuarioService);

        // 3. Configuramos MockMvc
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        // 4. Ejecutamos la petición HTTP
        mockMvc.perform(
                get("/api/usuario/buscar/{idUsuario}", idUsuario))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(
                        "Usuario no encontrado"));

        // 5. Verificamos que se consultó el servicio
        verify(usuarioService).obtenerPorId(idUsuario);
    }
}
