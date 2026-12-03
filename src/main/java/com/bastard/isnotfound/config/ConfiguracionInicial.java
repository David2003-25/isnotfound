package com.bastard.isnotfound.config;

import java.util.Arrays;
import java.util.HashSet;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;

@Configuration
public class ConfiguracionInicial {

    @Bean
    CommandLineRunner crearDatosIniciales(
            Environment environment,
            EmpresaRepository empresaRepository,
            SucursalRepository sucursalRepository,
            SerieRepository serieRepository,
            ModuloRepository moduloRepository,
            RolRepository rolRepository,
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transactionTemplate,
            FechaPeruService fechaPeruService,
            @Value("${BOOTSTRAP_EMPRESA_RUC:${inicial.empresa.ruc:}}") String ruc,
            @Value("${BOOTSTRAP_EMPRESA_RAZON_SOCIAL:${inicial.empresa.razon-social:}}") String razonSocial,
            @Value("${BOOTSTRAP_ADMIN_CORREO:${inicial.admin.correo:}}") String correo,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:${inicial.admin.password:}}") String password) {

        return args -> {
            boolean esProd = Arrays.asList(environment.getActiveProfiles()).contains("prod");
            if (esProd) {
                String dbUrl = environment.getProperty("spring.datasource.url", "");
                if (!dbUrl.startsWith("jdbc:postgresql://")) {
                    throw new IllegalStateException(
                            "En perfil prod la base de datos debe ser PostgreSQL (jdbc:postgresql://)");
                }
                if (dbUrl.contains("sslmode=disable")) {
                    throw new IllegalStateException("En perfil prod no está permitido sslmode=disable");
                }
            }

            transactionTemplate.executeWithoutResult(status -> {
                // 1. Sembrar módulos de forma idempotente
                String[][] datosModulos = {
                        { "USUARIOS", "Usuarios" },
                        { "EMPRESA", "Empresa" },
                        { "PRODUCTOS", "Productos" },
                        { "ALMACENES", "Almacenes" },
                        { "COMPRAS", "Compras" },
                        { "VENTAS", "Ventas" },
                        { "NOTIFICACIONES", "Notificaciones" }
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

                // 2. Recuperar o crear empresa inicial (sin sobreescribir existente)
                Empresa empresa = empresaRepository.findAll().stream().findFirst().orElse(null);
                if (empresa == null) {
                    if (isBlank(ruc) || isBlank(razonSocial)) {
                        throw new IllegalStateException(
                                "Base de datos vacía: debe definir BOOTSTRAP_EMPRESA_RUC y BOOTSTRAP_EMPRESA_RAZON_SOCIAL");
                    }
                    Empresa nueva = new Empresa();
                    nueva.setRuc(ruc.trim());
                    nueva.setRazonSocial(razonSocial.trim());
                    nueva.setCreacion(fechaPeruService.ahora());
                    empresa = empresaRepository.save(nueva);
                }

                // 3. Sucursal principal idempotente
                Empresa empresaFinal = empresa;
                Sucursal sucursal = sucursalRepository
                        .findByEmpresaIdAndCodigoEstablecimiento(empresaFinal.getId(), "0000")
                        .orElseGet(() -> sucursalRepository.findAll().stream().findFirst().orElseGet(() -> {
                            Sucursal nueva = new Sucursal();
                            nueva.setEmpresa(empresaFinal);
                            nueva.setCodigoEstablecimiento("0000");
                            nueva.setNombre("Sucursal Principal");
                            return sucursalRepository.save(nueva);
                        }));

                // 4. Rol administrador estable idempotente
                Rol rol = rolRepository.findFirstByEsAdministradorTrue()
                        .or(() -> rolRepository.findByNombre("ADMINISTRADOR"))
                        .orElseGet(() -> {
                            Rol nuevo = new Rol();
                            nuevo.setNombre("ADMINISTRADOR");
                            nuevo.setEsAdministrador(true);
                            nuevo.setModulos(new HashSet<>(modulos));
                            return rolRepository.save(nuevo);
                        });
                if (!Boolean.TRUE.equals(rol.getEsAdministrador())) {
                    rol.setEsAdministrador(true);
                    rol.setModulos(new HashSet<>(modulos));
                    rol = rolRepository.save(rol);
                }

                // 5. Usuario administrador inicial (sin resetear hash si ya existe algún
                // administrador)
                if (usuarioRepository.count() == 0) {
                    if (isBlank(correo) || isBlank(password)) {
                        throw new IllegalStateException(
                                "No existen usuarios: debe definir BOOTSTRAP_ADMIN_CORREO y BOOTSTRAP_ADMIN_PASSWORD");
                    }
                    Usuario usuario = new Usuario();
                    usuario.setNombre("Administrador");
                    usuario.setApellido("Sistema");
                    usuario.setCorreo(correo.trim().toLowerCase());
                    usuario.setPasswordHash(passwordEncoder.encode(password));
                    usuario.setSucursal(sucursal);
                    usuario.setRol(rol);
                    usuario.setEstado(true);
                    usuarioRepository.save(usuario);
                }

                // Series de fixture exclusivamente en pruebas; nunca crear series operativas automáticamente.
                if (!Arrays.asList(environment.getActiveProfiles()).stream().anyMatch(p -> p.equals("test") || p.equals("test-h2"))) return;
                String[][] seriesDefecto = {
                        { "PEDIDO", "P001" },
                        { "COMPRA", "C001" },
                        { "PROFORMA", "PF01" },
                        { "VENTA", "V001" },
                        { "FACTURA", "F001" },
                        { "NOTA_CREDITO", "NC01" },
                        { "NOTA_DEBITO", "ND01" },
                        { "GRE", "T001" },
                        { "TRASLADO", "TR01" },
                        { "DEVOLUCION", "D001" }
                };
                for (String[] s : seriesDefecto) {
                    if (!serieRepository.existsByTipoDocumentoAndSerie(s[0], s[1])) {
                        Serie serie = new Serie();
                        serie.setSucursal(sucursal);
                        serie.setTipoDocumento(s[0]);
                        serie.setSerie(s[1]);
                        serie.setUltimoCorrelativo(0L);
                        serie.setEstado(true);
                        serieRepository.save(serie);
                    }
                }
            });
        };
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }
}
