# Plan de Implementación: Capa Repository
**Proyecto**: Yolaoka ERP - Backend REST API  
**Tecnología**: Spring Data JPA, Hibernate, Java 21  
**Principio rector**: **Responsabilidad Única Exclusiva (SRP)** y **KISS** (Keep It Simple, Stupid).

---

## 1. Principio Fundamental y Regla de Oro

> [!IMPORTANT]
> **Acceso Exclusivo a la Base de Datos**:
> La **Capa Repository** es la **única** autorizada en todo el sistema para acceder, consultar o modificar la base de datos.
> - **Ninguna otra capa** (ni `service`, ni `controller`) ejecutará consultas SQL, invocará `EntityManager` o accederá directamente a los datos.
> - La capa `service` **solo consumirá** las interfaces repository inyectadas para obtener entidades y persistir cambios.
> - La capa `repository` **no contiene lógica de negocio**, validaciones operativas ni cálculos comerciales; solo traduce requerimientos de datos en consultas optimizadas hacia SQL Server.

---

## 2. Convenciones de Diseño de la Capa Repository

1. **Extensión Base**:
   - Todas las interfaces extenderán `JpaRepository<Entidad, ID>` (donde `ID` es `UUID` o `Integer` según la entidad).
2. **Métodos Derivados de Spring Data JPA (Query Methods)**:
   - Uso de nombres estándar semánticos: `findBy...`, `existsBy...`, `countBy...`, `deleteBy...`.
   - Soporte de ordenamiento y filtrado por estado (`findByEstadoTrue`, `OrderByFechaMovimientoDesc`).
3. **Consultas Personalizadas (`@Query`)**:
   - Solo cuando la consulta requiera filtros calculados o agregaciones específicas (por ejemplo, Kardex por producto y almacén, o detección de bajo stock según RN085).
   - Siempre usando JPQL simple y limpio o consultas nativas si fuera indispensable.

---

## 3. Estructura de Paquetes y Repositorios

Las interfaces se distribuirán en `com.bastard.isnotfound.repository.*` reflejando los subpaquetes del `model`:

```text
com.bastard.isnotfound.repository
├── auditoria
│   └── AuditoriaEventoRepository.java
├── catalogo
│   ├── CategoriaRepository.java
│   ├── ProductoPresentacionRepository.java
│   ├── ProductoProveedorRepository.java
│   ├── ProductoRepository.java
│   └── UnidadMedidaRepository.java
├── compras
│   ├── CompraRepository.java
│   ├── DetalleCompraRepository.java
│   ├── DetallePedidoRepository.java
│   ├── PedidoRepository.java
│   └── ProveedorRepository.java
├── empresa
│   ├── EmpresaRepository.java
│   ├── SerieRepository.java
│   └── SucursalRepository.java
├── inventario
│   ├── AlmacenRepository.java
│   ├── MovimientoInventarioRepository.java
│   └── ProductoAlmacenRepository.java
├── notificaciones
│   ├── NotificacionRepository.java
│   └── NotificacionUsuarioRepository.java
├── seguridad
│   ├── PermisoRepository.java
│   ├── SesionRepository.java
│   └── UsuarioRepository.java
└── ventas
    ├── ClienteRepository.java
    ├── DetalleProformaRepository.java
    ├── DetalleVentaRepository.java
    ├── ProformaRepository.java
    └── VentaRepository.java
```

---

## 4. Detalle de Repositorios y Métodos Clave

### 4.1. Módulo `empresa`
1. **`EmpresaRepository extends JpaRepository<Empresa, UUID>`**
   - `Optional<Empresa> findByRuc(String ruc)`
   - `boolean existsByRuc(String ruc)`
2. **`SucursalRepository extends JpaRepository<Sucursal, UUID>`**
   - `List<Sucursal> findByEmpresaId(UUID empresaId)`
   - `Optional<Sucursal> findByEmpresaIdAndCodigoEstablecimiento(UUID empresaId, String codigoEstablecimiento)`
   - `List<Sucursal> findByEstado(Boolean estado)`
   - `boolean existsByEmpresaIdAndCodigoEstablecimiento(UUID empresaId, String codigoEstablecimiento)`
3. **`SerieRepository extends JpaRepository<Serie, UUID>`**
   - `Optional<Serie> findBySucursalIdAndTipoDocumentoAndSerie(UUID sucursalId, String tipoDocumento, String serie)`
   - `List<Serie> findBySucursalId(UUID sucursalId)`
   - `List<Serie> findBySucursalIdAndTipoDocumentoAndEstadoTrue(UUID sucursalId, String tipoDocumento)`
   - `boolean existsBySucursalIdAndTipoDocumentoAndSerie(UUID sucursalId, String tipoDocumento, String serie)`
   - `long countBySucursalIdAndEstadoTrue(UUID sucursalId)` *(para RN015: validar que no tenga series en uso antes de desactivar)*

---

### 4.2. Módulo `seguridad`
4. **`UsuarioRepository extends JpaRepository<Usuario, UUID>`**
   - `Optional<Usuario> findByCorreo(String correo)` *(RN001: autenticación exclusiva por correo)*
   - `boolean existsByCorreo(String correo)`
   - `List<Usuario> findBySucursalId(UUID sucursalId)` *(RN002)*
   - `List<Usuario> findByEstado(Boolean estado)` *(RN004, RN005)*
5. **`PermisoRepository extends JpaRepository<Permiso, UUID>`**
   - `Optional<Permiso> findByNombre(String nombre)`
   - `boolean existsByNombre(String nombre)`
6. **`SesionRepository extends JpaRepository<Sesion, UUID>`**
   - `Optional<Sesion> findByTokenAndEstadoTrue(byte[] token)` *(RN007: validación de sesión activa)*
   - `List<Sesion> findByUsuarioIdAndEstadoTrue(UUID usuarioId)` *(RN006: invalidar sesiones activas de usuario desactivado)*

---

### 4.3. Módulo `auditoria`
7. **`AuditoriaEventoRepository extends JpaRepository<AuditoriaEvento, UUID>`**
   - `List<AuditoriaEvento> findByUsuarioIdOrderByFechaDesc(UUID usuarioId)` *(RN008)*
   - `List<AuditoriaEvento> findByModuloOrderByFechaDesc(String modulo)`
   - `List<AuditoriaEvento> findByEntidadAndEntidadIdOrderByFechaDesc(String entidad, String entidadId)`
   - `List<AuditoriaEvento> findByFechaBetweenOrderByFechaDesc(LocalDateTime inicio, LocalDateTime fin)`

---

### 4.4. Módulo `catalogo`
8. **`CategoriaRepository extends JpaRepository<Categoria, Integer>`**
   - `Optional<Categoria> findByNombre(String nombre)`
   - `boolean existsByNombre(String nombre)`
   - `List<Categoria> findByEstado(Boolean estado)`
9. **`UnidadMedidaRepository extends JpaRepository<UnidadMedida, Integer>`**
   - `Optional<UnidadMedida> findByCodigo(String codigo)`
   - `boolean existsByCodigo(String codigo)`
10. **`ProductoRepository extends JpaRepository<Producto, UUID>`**
    - `Optional<Producto> findByCodigoProducto(String codigoProducto)` *(RN016)*
    - `boolean existsByCodigoProducto(String codigoProducto)`
    - `List<Producto> findByCategoriaId(Integer categoriaId)` *(RN017)*
    - `List<Producto> findByEstado(Boolean estado)`
    - Consulta de bajo stock *(RN085)*:
      ```java
      @Query("SELECT p FROM Producto p WHERE p.estado = true AND (p.stockFisico - p.stockReservado - p.stockRevision) <= p.stockMinimo")
      List<Producto> findProductosConBajoStock();
      ```
11. **`ProductoPresentacionRepository extends JpaRepository<ProductoPresentacion, UUID>`**
    - `List<ProductoPresentacion> findByProductoId(UUID productoId)` *(RN019)*
    - `List<ProductoPresentacion> findByProductoIdAndEstadoTrue(UUID productoId)` *(RN024)*
    - `Optional<ProductoPresentacion> findByProductoIdAndNombre(UUID productoId, String nombre)`
    - `boolean existsByProductoIdAndNombre(UUID productoId, String nombre)`
12. **`ProductoProveedorRepository extends JpaRepository<ProductoProveedor, UUID>`**
    - `List<ProductoProveedor> findByProductoId(UUID productoId)` *(RN025)*
    - `List<ProductoProveedor> findByProveedorId(UUID proveedorId)`
    - `Optional<ProductoProveedor> findByProductoIdAndProveedorId(UUID productoId, UUID proveedorId)` *(RN026)*
    - `boolean existsByProductoIdAndProveedorId(UUID productoId, UUID proveedorId)`

---

### 4.5. Módulo `compras`
13. **`ProveedorRepository extends JpaRepository<Proveedor, UUID>`**
    - `Optional<Proveedor> findByTipoDocumentoAndNumeroDocumento(String tipoDocumento, String numeroDocumento)`
    - `boolean existsByTipoDocumentoAndNumeroDocumento(String tipoDocumento, String numeroDocumento)`
    - `List<Proveedor> findByEstado(Boolean estado)`
14. **`PedidoRepository extends JpaRepository<Pedido, UUID>`**
    - `List<Pedido> findByProveedorId(UUID proveedorId)`
    - `List<Pedido> findByEstado(String estado)`
    - `List<Pedido> findByFechaRegistroBetween(LocalDateTime inicio, LocalDateTime fin)`
15. **`DetallePedidoRepository extends JpaRepository<DetallePedido, UUID>`**
    - `List<DetallePedido> findByPedidoId(UUID pedidoId)`
16. **`CompraRepository extends JpaRepository<Compra, UUID>`**
    - `List<Compra> findByProveedorId(UUID proveedorId)`
    - `Optional<Compra> findByPedidoId(UUID pedidoId)` *(RN028, límite 1 compra por pedido)*
    - `boolean existsByPedidoId(UUID pedidoId)`
    - `List<Compra> findByFechaRegistroBetween(LocalDateTime inicio, LocalDateTime fin)`
17. **`DetalleCompraRepository extends JpaRepository<DetalleCompra, UUID>`**
    - `List<DetalleCompra> findByCompraId(UUID compraId)`

---

### 4.6. Módulo `ventas`
18. **`ClienteRepository extends JpaRepository<Cliente, UUID>`**
    - `Optional<Cliente> findByRuc(String ruc)`
    - `boolean existsByRuc(String ruc)`
    - `List<Cliente> findByEstado(Boolean estado)`
    - `List<Cliente> findByRazonSocialContainingIgnoreCase(String razonSocial)`
19. **`ProformaRepository extends JpaRepository<Proforma, UUID>`**
    - `List<Proforma> findByClienteId(UUID clienteId)`
    - `List<Proforma> findByUsuarioId(UUID usuarioId)`
    - `List<Proforma> findByEstado(String estado)`
    - `List<Proforma> findByFechaProformaBetween(LocalDate inicio, LocalDate fin)`
20. **`DetalleProformaRepository extends JpaRepository<DetalleProforma, UUID>`**
    - `List<DetalleProforma> findByProformaId(UUID proformaId)`
21. **`VentaRepository extends JpaRepository<Venta, UUID>`**
    - `Optional<Venta> findByNumeroVenta(String numeroVenta)`
    - `boolean existsByNumeroVenta(String numeroVenta)`
    - `List<Venta> findByClienteId(UUID clienteId)`
    - `Optional<Venta> findByProformaId(UUID proformaId)` *(RN049)*
    - `List<Venta> findByEstado(String estado)`
    - `List<Venta> findByFechaVentaBetween(LocalDateTime inicio, LocalDateTime fin)`
22. **`DetalleVentaRepository extends JpaRepository<DetalleVenta, UUID>`**
    - `List<DetalleVenta> findByVentaId(UUID ventaId)`
    - `List<DetalleVenta> findByVentaIdAndCantidadGreaterThan(UUID ventaId, BigDecimal cantidad)` *(RN056: productos con despacho pendiente)*

---

### 4.7. Módulo `inventario`
23. **`AlmacenRepository extends JpaRepository<Almacen, UUID>`**
    - `List<Almacen> findBySucursalId(UUID sucursalId)` *(RN037)*
    - `Optional<Almacen> findBySucursalIdAndCodigo(UUID sucursalId, String codigo)` *(RN038)*
    - `boolean existsBySucursalIdAndCodigo(UUID sucursalId, String codigo)`
    - `List<Almacen> findByEstado(Boolean estado)`
    - `long countBySucursalIdAndEstadoTrue(UUID sucursalId)` *(RN015: validar que no existan almacenes activos antes de desactivar sucursal)*
24. **`ProductoAlmacenRepository extends JpaRepository<ProductoAlmacen, UUID>`**
    - `Optional<ProductoAlmacen> findByAlmacenIdAndProductoId(UUID almacenId, UUID productoId)` *(RN039)*
    - `List<ProductoAlmacen> findByAlmacenId(UUID almacenId)`
    - `List<ProductoAlmacen> findByProductoId(UUID productoId)`
    - `boolean existsByAlmacenIdAndProductoId(UUID almacenId, UUID productoId)`
25. **`MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, UUID>`**
    - `List<MovimientoInventario> findByProductoAlmacenIdOrderByFechaMovimientoDesc(UUID productoAlmacenId)`
    - Kardex por producto y almacén *(RN034, RN048)*:
      ```java
      @Query("SELECT m FROM MovimientoInventario m WHERE m.productoAlmacen.producto.id = :productoId AND m.productoAlmacen.almacen.id = :almacenId ORDER BY m.fechaMovimiento DESC")
      List<MovimientoInventario> findKardex(@Param("productoId") UUID productoId, @Param("almacenId") UUID almacenId);
      ```
    - `List<MovimientoInventario> findByDocumentoOrigenId(UUID documentoOrigenId)`

---

### 4.8. Módulo `notificaciones`
26. **`NotificacionRepository extends JpaRepository<Notificacion, UUID>`**
    - `List<Notificacion> findByTipo(String tipo)`
    - `List<Notificacion> findByFechaNotificacionBetweenOrderByFechaNotificacionDesc(LocalDateTime inicio, LocalDateTime fin)`
27. **`NotificacionUsuarioRepository extends JpaRepository<NotificacionUsuario, UUID>`**
    - `List<NotificacionUsuario> findByUsuarioId(UUID usuarioId)` *(RN080)*
    - `List<NotificacionUsuario> findByUsuarioIdAndLeida(UUID usuarioId, Boolean leida)` *(RN081)*
    - `Optional<NotificacionUsuario> findByNotificacionIdAndUsuarioId(UUID notificacionId, UUID usuarioId)` *(RN084)*
    - `boolean existsByNotificacionIdAndUsuarioId(UUID notificacionId, UUID usuarioId)`

---

## 5. Estrategia de Creación y Verificación

1. **Paso 1**: Crear los 27 repositorios en sus respectivos paquetes bajo `com.bastard.isnotfound.repository.*`.
2. **Paso 2**: Asegurar imports limpios de los modelos y las anotaciones `@Query`, `@Param`, `@Repository`.
3. **Paso 3**: Compilar con `./mvnw test-compile` para certificar que todas las consultas derivadas y JPQL sean válidas y compilen perfectamente.
4. **Paso 4**: Presentar la entrega de la Capa Repository al usuario para su revisión y aprobación antes de pasar a la Capa Service.

