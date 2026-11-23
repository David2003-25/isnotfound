package com.bastard.isnotfound.config;

import java.util.Arrays;
import java.util.HashSet;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;

@Configuration
@Profile("dev")
public class ConfiguracionInicial {

    @Bean
    CommandLineRunner crearDatosIniciales(
            EmpresaRepository empresaRepository,
            SucursalRepository sucursalRepository,
            ModuloRepository moduloRepository,
            RolRepository rolRepository,
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transactionTemplate,
            @Value("${inicial.empresa.ruc}") String ruc,
            @Value("${inicial.empresa.razon-social}") String razonSocial,
            @Value("${inicial.admin.correo}") String correo,
            @Value("${inicial.admin.password}") String password) {

        return args -> transactionTemplate.executeWithoutResult(status -> {

            // 1. Crear o recuperar empresa
            Empresa empresa = empresaRepository.findByRuc(ruc)
                    .orElseGet(() -> {
                        Empresa nueva = new Empresa();
                        nueva.setRuc(ruc);
                        nueva.setRazonSocial(razonSocial);
                        return empresaRepository.save(nueva);
                    });

            // 2. Crear o recuperar sucursal
            Sucursal sucursal = sucursalRepository
                    .findByEmpresaIdAndCodigoEstablecimiento(
                            empresa.getId(), "0000")
                    .orElseGet(() -> {
                        Sucursal nueva = new Sucursal();
                        nueva.setEmpresa(empresa);
                        nueva.setCodigoEstablecimiento("0000");
                        nueva.setNombre("Sucursal Principal");
                        return sucursalRepository.save(nueva);
                    });

            // 3. Crear o recuperar módulos
            String[][] datosModulos = {
                    { "USUARIOS", "Usuarios" },
                    { "EMPRESA", "Empresa" },
                    { "PRODUCTOS", "Productos" },
                    { "ALMACENES", "Almacenes" },
                    { "COMPRAS", "Compras" },
                    { "VENTAS", "Ventas" }
            };

            var modulos = Arrays.stream(datosModulos)
                    .map(datos -> moduloRepository
                            .findByCodigo(datos[0])
                            .orElseGet(() -> {
                                Modulo modulo = new Modulo();
                                modulo.setCodigo(datos[0]);
                                modulo.setNombre(datos[1]);
                                return moduloRepository.save(modulo);
                            }))
                    .toList();

            // 4. Crear o recuperar rol administrador
            Rol rol = rolRepository.findByNombre("ADMINISTRADOR")
                    .orElseGet(() -> {
                        Rol nuevo = new Rol();
                        nuevo.setNombre("ADMINISTRADOR");
                        return rolRepository.save(nuevo);
                    });

            rol.setModulos(new HashSet<>(modulos));
            rolRepository.save(rol);

            // 5. Crear usuario administrador si no existe
            if (!usuarioRepository.existsByCorreo(correo)) {

                Usuario usuario = new Usuario();
                usuario.setNombre("Administrador");
                usuario.setApellido("Sistema");
                usuario.setCorreo(correo);
                usuario.setPasswordHash(
                        passwordEncoder.encode(password));
                usuario.setSucursal(sucursal);
                usuario.setRol(rol);
                usuario.setEstado(true);

                usuarioRepository.save(usuario);
            }
        });
    }
}
