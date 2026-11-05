# Plan de Implementación: Capa Model (Entidades JPA)
**Proyecto**: Yolaoka ERP - Backend REST API  
**Tecnología**: Spring Boot (Java 21), Spring Data JPA, Hibernate, SQL Server (schema `dbo`)  
**Principio rector**: **KISS** (Keep It Simple, Stupid), Alta Cohesión y Bajo Acoplamiento.

---

## 1. Alcance y Reglas de Diseño de la Capa Model

1. **Estructura Estándar de cada Entidad** (conforme a `database/ejemplo.txt`):
   - Anotaciones base: `@Entity`, `@Table(name = "...", schema = "dbo")`, `@Getter`, `@Setter`, `@NoArgsConstructor`.
   - Implementar `Serializable`.
   - Claves primarias:
     - Tablas con `UNIQUEIDENTIFIER`: `UUID id` con `@Id @GeneratedValue(strategy = GenerationType.UUID)`.
     - Tablas con `INT IDENTITY(1,1)` (`categorias`, `unidades_medidas`): `Integer id` con `@Id @GeneratedValue(strategy = GenerationType.IDENTITY)`.
   - Tipos de fecha:
     - `DATETIME2(0)` $\rightarrow$ `LocalDateTime`.
     - `DATE` $\rightarrow$ `LocalDate`.
   - Tipos numéricos:
     - `DECIMAL(...)` $\rightarrow$ `BigDecimal`.
     - `BIGINT` $\rightarrow$ `Long`.
   - Validaciones Bean Validation (`jakarta.validation.constraints`):
     - `@NotBlank`, `@Size`, `@NotNull`, `@Positive`, etc., alineadas a las restricciones de `isnotfound.sql`.

2. **Regla de Tablas Intermedias (Muchos a Muchos)**:
   - **`usuarios_permisos`**: No tendrá clase de entidad. Se mapea exclusivamente como atributo `@ManyToMany` en `Usuario`:
     ```java
     @ManyToMany(fetch = FetchType.LAZY)
     @JoinTable(
         name = "usuarios_permisos",
         schema = "dbo",
         joinColumns = @JoinColumn(name = "usuario_id"),
         inverseJoinColumns = @JoinColumn(name = "permiso_id")
     )
     private Set<Permiso> permisos = new HashSet<>();
     ```
   - **Tablas intermedias con payload/atributos propios**:
     - `productos_proveedor`: Contiene precio referencial, código de proveedor y moneda. Es FK de pedidos y compras $\rightarrow$ Entidad `ProductoProveedor`.
     - `productos_almacenes`: Contiene stock físico y stock en revisión. Es FK de movimientos de inventario $\rightarrow$ Entidad `ProductoAlmacen`.
     - `notificaciones_usuarios`: Contiene estado de lectura (`leida`) y fecha de lectura por usuario $\rightarrow$ Entidad `NotificacionUsuario`.

3. **Independencia de Capas**:
   - Las entidades solo representan la persistencia y sus relaciones en base de datos.
   - No contienen lógica de negocio compleja ni consultas (eso pertenecerá a la capa `service` y `repository`).

---

## 2. Preparación Previa: Dependencias

Antes de crear los modelos, se agregará en `pom.xml`:
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
```
Esto habilita `@NotBlank`, `@Size`, `@NotNull` que se usarán en las entidades y posteriormente en los `RequestDTO`.

---

## 3. Detalle de Entidades por Paquete

El paquete raíz es `com.bastard.isnotfound.model`.

### 3.1. Paquete `model.empresa`

1. **`Empresa`** (`dbo.empresa`)
   - `id`: `UUID` (PK)
   - `ruc`: `String(11)` (`@NotBlank`, `@Size(max = 11)`)
   - `razonSocial`: `String(255)` (`@NotBlank`)
   - `nombreComercial`: `String(255)`
   - `direccionFiscal`: `String(255)`
   - `ubigeo`: `String(6)`
   - `departamento`, `provincia`, `distrito`: `String(50)`
   - `telefono`: `String(20)`, `email`: `String(255)`
   - `logo`: `String(500)`, `ambiente`: `String(30)`
   - `certificadoPath`: `String(500)`, `certificadoPassword`: `String(1000)`
   - `certificadoVencimiento`: `LocalDate`
   - `solUsuario`: `String(100)`, `solClave`: `String(1000)`
   - `greClientId`: `String(255)`, `greClientSecret`: `String(1000)`
   - `creacion`: `LocalDateTime` (updatable = false)
   - `modificacion`: `LocalDateTime`

2. **`Sucursal`** (`dbo.sucursales`)
   - `id`: `UUID` (PK)
   - `empresa`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "empresa_id", nullable = false) Empresa`
   - `codigoEstablecimiento`: `String(12)` (`@NotBlank`)
   - `nombre`: `String(100)` (`@NotBlank`)
   - `direccion`: `String(255)`, `ubigeo`: `String(6)`
   - `departamento`, `provincia`, `distrito`: `String(50)`
   - `telefono`: `String(20)`, `email`: `String(255)`
   - `estado`: `Boolean` (default `true`)

3. **`Serie`** (`dbo.series`)
   - `id`: `UUID` (PK)
   - `sucursal`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "sucursal_id", nullable = false) Sucursal`
   - `tipoDocumento`: `String(30)` (`@NotBlank`)
   - `serie`: `String(12)` (`@NotBlank`)
   - `estado`: `Boolean` (default `true`)
   - `ultimoCorrelativo`: `Long` (default `0L`)

---

### 3.2. Paquete `model.seguridad`

4. **`Permiso`** (`dbo.permisos`)
   - `id`: `UUID` (PK)
   - `nombre`: `String(50)` (`@NotBlank`, único)
   - `descripcion`: `String(255)`

5. **`Usuario`** (`dbo.usuarios`)
   - `id`: `UUID` (PK)
   - `sucursal`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "sucursal_id", nullable = false) Sucursal`
   - `nombre`: `String(50)` (`@NotBlank`)
   - `apellido`: `String(50)` (`@NotBlank`)
   - `correo`: `String(255)` (`@NotBlank`, único, login según RN001)
   - `passwordHash`: `String(255)` (`@NotBlank`)
   - `estado`: `Boolean` (default `true`, RN004)
   - **`permisos`**: `@ManyToMany` con `@JoinTable(name = "usuarios_permisos", ...)` $\rightarrow$ `Set<Permiso>`

6. **`Sesion`** (`dbo.sesiones`)
   - `idSesion`: `UUID` (PK, `@Column(name = "id_sesion")`)
   - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", nullable = false) Usuario`
   - `token`: `byte[]` (`VARBINARY(32)`, hash SHA-256)
   - `fechaInicio`: `LocalDateTime` (default now)
   - `fechaVencimiento`: `LocalDateTime` (`@NotNull`)
   - `ip`: `String(45)`, `userAgent`: `String(1024)`
   - `estado`: `Boolean` (default `true`, RN006)
   - `ultimaActividad`: `LocalDateTime`

---

### 3.3. Paquete `model.auditoria`

7. **`AuditoriaEvento`** (`dbo.auditorias_eventos`)
   - `idAuditoria`: `UUID` (PK, `@Column(name = "id_auditoria")`)
   - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id") Usuario` (opcional si es acción del sistema)
   - `sesion`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "sesion_id") Sesion` (opcional)
   - `modulo`: `String(50)` (`@NotBlank`)
   - `accion`: `String(50)` (`@NotBlank`)
   - `entidad`: `String(100)` (`@NotBlank`)
   - `entidadId`: `String(100)`
   - `fecha`: `LocalDateTime` (default now, updatable = false)
   - `descripcion`: `String(500)`

---

### 3.4. Paquete `model.catalogo`

8. **`Categoria`** (`dbo.categorias`)
   - `id`: `Integer` (`IDENTITY`, PK)
   - `nombre`: `String(25)` (`@NotBlank`, único)
   - `descripcion`: `String(255)`
   - `estado`: `Boolean` (default `true`)

9. **`UnidadMedida`** (`dbo.unidades_medidas`)
   - `id`: `Integer` (`IDENTITY`, PK)
   - `nombre`: `String(50)` (`@NotBlank`)
   - `codigo`: `String(10)` (`@NotBlank`, único)

10. **`Producto`** (`dbo.productos`)
    - `id`: `UUID` (PK)
    - `categoria`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "categoria_id", nullable = false) Categoria`
    - `unidadMedida`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "unidad_medida_id", nullable = false) UnidadMedida`
    - `nombre`: `String(100)` (`@NotBlank`)
    - `codigoProducto`: `String(8)` (`@NotBlank`, único)
    - `pesoUnitario`: `BigDecimal`
    - `precioUnitarioVenta`: `BigDecimal`
    - `stockMinimo`: `BigDecimal` (default 0)
    - `stockFisico`: `BigDecimal` (default 0)
    - `stockReservado`: `BigDecimal` (default 0, RN041, RN051)
    - `stockRevision`: `BigDecimal` (default 0, RN043, RN070)
    - `stockDisponible`: `BigDecimal` (`@Column(name = "stock_disponible", insertable = false, updatable = false)`, columna calculada en BD)
    - `estado`: `Boolean` (default `true`)

11. **`ProductoPresentacion`** (`dbo.productos_presentaciones`)
    - `id`: `UUID` (PK)
    - `producto`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_id", nullable = false) Producto`
    - `nombre`: `String(100)` (`@NotBlank`)
    - `cantidadPresentacion`: `BigDecimal` (`@NotNull`, factor de conversión a unidad base, RN020)
    - `estado`: `Boolean` (default `true`, RN024)

12. **`ProductoProveedor`** (`dbo.productos_proveedor`)
    - `id`: `UUID` (PK)
    - `producto`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_id", nullable = false) Producto`
    - `proveedor`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "proveedor_id", nullable = false) Proveedor`
    - `precioReferencial`: `BigDecimal` (RN026, RN035)
    - `codigoProveedor`: `String(50)`
    - `moneda`: `String(3)` (USD/PEN)

---

### 3.5. Paquete `model.compras`

13. **`Proveedor`** (`dbo.proveedores`)
    - `id`: `UUID` (PK)
    - `tipoDocumento`: `String(11)`
    - `numeroDocumento`: `String(25)`
    - `razonSocial`: `String(255)` (`@NotBlank`)
    - `nombreComercial`: `String(255)`
    - `correoElectronico`: `String(255)`
    - `telefono`: `String(15)`, `pais`: `String(25)`, `direccion`: `String(255)`, `contacto`: `String(150)`
    - `estado`: `Boolean` (default `true`)

14. **`Pedido`** (`dbo.pedidos`)
    - `id`: `UUID` (PK)
    - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", nullable = false) Usuario`
    - `proveedor`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "proveedor_id", nullable = false) Proveedor`
    - `serie`: `String(12)`, `correlativo`: `String(20)`
    - `fechaRegistro`: `LocalDateTime`
    - `moneda`: `String(3)` (`@NotBlank`)
    - `subtotal`, `descuentos`, `otrosCargos`, `igv`, `importeTotal`: `BigDecimal`
    - `fechaEstimada`: `LocalDate`
    - `estado`: `String(20)` (`@NotBlank`)

15. **`DetallePedido`** (`dbo.detalles_pedido`)
    - `id`: `UUID` (PK)
    - `pedido`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "pedido_id", nullable = false) Pedido`
    - `productoProveedor`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_proveedor_id", nullable = false) ProductoProveedor`
    - `productoPresentacion`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_presentacion_id") ProductoPresentacion` (opcional)
    - `cantidad`, `precioUnitario`, `descuento`, `total`: `BigDecimal`

16. **`Compra`** (`dbo.compras`)
    - `id`: `UUID` (PK)
    - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", nullable = false) Usuario`
    - `pedido`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "pedido_id") Pedido` (opcional, RN028)
    - `proveedor`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "proveedor_id", nullable = false) Proveedor`
    - `fechaRegistro`: `LocalDateTime`
    - `moneda`: `String(3)` (`@NotBlank`)
    - `subtotal`, `otrosCargos`, `descuentos`, `igv`, `importeTotal`: `BigDecimal`

17. **`DetalleCompra`** (`dbo.detalles_compra`)
    - `id`: `UUID` (PK)
    - `compra`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "compra_id", nullable = false) Compra`
    - `productoProveedor`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_proveedor_id", nullable = false) ProductoProveedor`
    - `productoPresentacion`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_presentacion_id") ProductoPresentacion` (opcional)
    - `cantidad`, `precioUnitario`, `descuento`, `total`: `BigDecimal`

---

### 3.6. Paquete `model.ventas`

18. **`Cliente`** (`dbo.clientes`)
    - `id`: `UUID` (PK)
    - `ruc`: `String(11)` (`@NotBlank`, único)
    - `razonSocial`: `String(255)` (`@NotBlank`)
    - `correoElectronico`: `String(255)`
    - `telefono`: `String(12)`
    - `ubigeo`: `String(6)`, `departamento`, `provincia`, `distrito`: `String(50)`
    - `direccion`: `String(255)`
    - `estado`: `Boolean` (default `true`)

19. **`Proforma`** (`dbo.proformas`)
    - `id`: `UUID` (PK)
    - `cliente`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "cliente_id", nullable = false) Cliente`
    - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", nullable = false) Usuario`
    - `serie`: `String(12)`, `numeroCorrelativo`: `String(20)`
    - `fechaProforma`: `LocalDate` (`@NotNull`)
    - `fechaVencimiento`: `LocalDate`
    - `subtotal`, `descuento`, `otrosCargos`, `igv`, `importeTotal`: `BigDecimal`
    - `estado`: `String(20)` (`@NotBlank`)
    - `observaciones`: `String(255)`

20. **`DetalleProforma`** (`dbo.detalles_proforma`)
    - `id`: `UUID` (PK)
    - `proforma`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "proforma_id", nullable = false) Proforma`
    - `producto`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_id", nullable = false) Producto`
    - `cantidad`, `precioUnitario`, `descuento`, `igv`, `total`: `BigDecimal`
    - `tipoAfeccion`: `String(2)`

21. **`Venta`** (`dbo.ventas`)
    - `id`: `UUID` (PK)
    - `numeroVenta`: `String(20)` (`@NotBlank`, único)
    - `cliente`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "cliente_id", nullable = false) Cliente`
    - `proforma`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "proforma_id") Proforma` (opcional, RN049)
    - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", nullable = false) Usuario`
    - `fechaVenta`: `LocalDateTime`
    - `subtotal`, `descuento`, `otrosCargos`, `igv`, `importeTotal`: `BigDecimal`
    - `formaPago`: `String(30)`
    - `estado`: `String(20)` (`@NotBlank`)

22. **`DetalleVenta`** (`dbo.detalles_ventas`)
    - `id`: `UUID` (PK)
    - `venta`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "venta_id", nullable = false) Venta`
    - `producto`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_id", nullable = false) Producto`
    - `cantidad`, `precioUnitario`, `descuento`, `igv`, `total`: `BigDecimal`
    - `tipoAfeccion`: `String(2)`
    - `cantidadDespachada`: `BigDecimal` (default 0, RN055, RN057)

---

### 3.7. Paquete `model.inventario`

23. **`Almacen`** (`dbo.almacenes`)
    - `id`: `UUID` (PK)
    - `sucursal`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "sucursal_id", nullable = false) Sucursal`
    - `responsable`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "responsable_id") Usuario` (opcional)
    - `codigo`: `String(8)` (`@NotBlank`, RN038)
    - `ubicacion`: `String(100)`
    - `ubigeo`: `String(6)`, `departamento`, `provincia`, `distrito`: `String(50)`
    - `estado`: `Boolean` (default `true`)

24. **`ProductoAlmacen`** (`dbo.productos_almacenes`)
    - `id`: `UUID` (PK)
    - `almacen`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "almacen_id", nullable = false) Almacen`
    - `producto`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_id", nullable = false) Producto`
    - `stockFisico`: `BigDecimal` (default 0, RN039, RN044)
    - `stockRevision`: `BigDecimal` (default 0, RN045)

25. **`MovimientoInventario`** (`dbo.movimientos_inventario`)
    - `id`: `UUID` (PK)
    - `productoAlmacen`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "producto_almacen_id", nullable = false) ProductoAlmacen`
    - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id") Usuario` (opcional)
    - `fechaMovimiento`: `LocalDateTime` (default now)
    - `tipo`: `String(2)` (`EN` = Entrada, `SA` = Salida, RN047)
    - `origenTipo`: `String(30)` (`COMPRA`, `GRE`, `AJUSTE`, `DEVOLUCION`, etc.)
    - `documentoOrigenId`: `UUID` (origen polimórfico sin FK física en BD)
    - `stockInicial`: `BigDecimal` (`@NotNull`)
    - `cantidad`: `BigDecimal` (`@NotNull`)
    - `stockResultante`: `BigDecimal` (`@NotNull`, Kardex RN048)
    - `descripcion`: `String(500)`

---

### 3.8. Paquete `model.notificaciones`

26. **`Notificacion`** (`dbo.notificaciones`)
    - `id`: `UUID` (PK)
    - `titulo`: `String(50)` (`@NotBlank`)
    - `descripcion`: `String(255)`
    - `fechaNotificacion`: `LocalDateTime` (default now)
    - `tipo`: `String(2)` (`@NotBlank`)

27. **`NotificacionUsuario`** (`dbo.notificaciones_usuarios`)
    - `id`: `UUID` (PK)
    - `notificacion`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "notificacion_id", nullable = false) Notificacion`
    - `usuario`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "usuario_id", nullable = false) Usuario`
    - `leida`: `Boolean` (default `false`, RN081, RN083)
    - `fechaLectura`: `LocalDateTime` (null si no está leída)

---

## 4. Estrategia de Creación y Verificación

1. **Paso 1**: Actualizar `pom.xml` para incluir `spring-boot-starter-validation`.
2. **Paso 2**: Crear los paquetes y las clases de entidades respetando el orden de dependencias:
   - Paquete `empresa` y `seguridad`.
   - Paquete `auditoria`.
   - Paquete `catalogo`.
   - Paquete `compras`.
   - Paquete `ventas`.
   - Paquete `inventario`.
   - Paquete `notificaciones`.
3. **Paso 3**: Validación de compilación ejecutando `./mvnw test-compile` para asegurar cero errores de tipos, importaciones o anotaciones.
4. **Paso 4**: Entrega y revisión con el usuario para aprobar la Capa Model antes de pasar a la Capa Repository.

