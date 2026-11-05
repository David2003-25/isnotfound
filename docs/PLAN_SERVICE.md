# Plan de Implementación: Capa Service (Lógica de Negocio y Reglas RN001–RN085)
**Proyecto**: Yolaoka ERP - Backend REST API  
**Tecnología**: Spring Boot (Java 21), Spring Data JPA, Transaccionalidad (`@Transactional`), BCrypt  
**Principio rector**: **Responsabilidad Única (SRP)**, **KISS** (Keep It Simple, Stupid) y **Robustez Transaccional**.

---

## 1. Principio Fundamental y Reglas de la Capa Service

> [!IMPORTANT]
> **Responsabilidad Exclusiva de Lógica de Negocio y Uso Mínimo de `@Transactional`**:
> - La **Capa Service** es el corazón operativo del sistema: valida reglas de negocio, calcula totales, sincroniza stocks y consume los repositorios.
> - **Acceso a Datos**: El Service **no ejecuta SQL ni accede directamente a la BD**; delega el 100% de las consultas y persistencias a la **Capa Repository**.
> - **Independencia de Protocolo**: El Service **no maneja objetos HTTP** (`HttpServletRequest`, `ResponseEntity`, códigos HTTP de respuesta). Eso le compete a la **Capa Controller**.
> - **Política de `@Transactional` (Mínimo e Identificado)**:
>   - **NO se usará `@Transactional` a nivel de clase** ni en operaciones estándar (búsquedas, listados, CRUD simple).
>   - **SOLO se usará a nivel de método** en los 5 procesos críticos multientidad donde un fallo a la mitad dejaría el inventario o la seguridad desincronizados:
>     1. `CompraService.registrarCompra`: Guarda compra + detalles + actualiza stock almacenes + actualiza stock global + genera Kardex.
>     2. `VentaService.registrarVenta`: Guarda venta + detalles + incrementa reserva global de stock.
>     3. `VentaService.anularVenta`: Actualiza estado + libera reservas globales de stock.
>     4. `InventarioService.registrarAjuste`: Modifica stock en almacén + stock global + genera Kardex.
>     5. `UsuarioService.desactivarUsuario`: Desactiva usuario + invalida masivamente sus sesiones activas (RN006).
>   - **En todos los demás servicios y métodos (14 servicios restantes), NO se utilizará `@Transactional`**.

---

## 2. Preparación Previa de Dependencias (Seguridad de Contraseñas)

Para cumplir con **RN001** (login con correo y contraseña encriptada) y hash seguro:
Se añadirá en `pom.xml`:
```xml
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-crypto</artifactId>
</dependency>
```
*Ventaja KISS*: Proporciona `BCryptPasswordEncoder` para encriptar y verificar contraseñas sin requerir la configuración pesada de filtros de Spring Security en esta etapa.

---

## 3. Estructura de Servicios por Módulo

Los servicios se ubicarán en `com.bastard.isnotfound.service.*`:

```text
com.bastard.isnotfound.service
├── auditoria
│   └── AuditoriaService.java
├── catalogo
│   ├── CategoriaService.java
│   ├── ProductoProveedorService.java
│   ├── ProductoService.java
│   └── UnidadMedidaService.java
├── compras
│   ├── CompraService.java
│   ├── PedidoService.java
│   └── ProveedorService.java
├── empresa
│   ├── EmpresaService.java
│   ├── SerieService.java
│   └── SucursalService.java
├── inventario
│   ├── AlmacenService.java
│   └── InventarioService.java
├── notificaciones
│   └── NotificacionService.java
├── seguridad
│   ├── AuthService.java
│   └── UsuarioService.java
└── ventas
    ├── ClienteService.java
    ├── ProformaService.java
    └── VentaService.java
```

---

## 4. Detalle de Servicios y Reglas de Negocio Implementadas

### 4.1. Módulo `seguridad`
1. **`UsuarioService`**:
   - Registro de colaboradores con validación de correo único y asignación a una sucursal (**RN002**).
   - Asignación y actualización de permisos individuales (**RN003**).
   - Desactivación de usuario (**RN004**) e invalidación inmediata de todas sus sesiones activas (**RN006**).
   - Reactivación de usuario (**RN005**).
   - Consulta y filtrado de usuarios por nombre, correo y estado.

2. **`AuthService`**:
   - Autenticación por correo y contraseña encriptada con BCrypt (**RN001**).
   - Validación de estado activo del usuario antes de permitir el acceso (**RN004**).
   - Generación y almacenamiento de sesión con hash SHA-256 del token, IP, User-Agent y expiración (**RN007**).
   - Cierre de sesión voluntario invalidando el token activo.

---

### 4.2. Módulo `auditoria`
3. **`AuditoriaService`**:
   - Registro centralizado de eventos (`registrarEvento`): registra usuario, sesión, módulo, acción, entidad afectada, ID de registro y fecha (**RN008**).
   - Consulta cronológica con filtros por usuario, entidad, módulo y rango de fechas.

---

### 4.3. Módulo `empresa`
4. **`EmpresaService`**:
   - Consulta de datos institucionales y fiscales (RUC, razón social, logo, certificados).
   - Actualización de configuración general y parámetros de operación.

5. **`SucursalService`**:
   - Registro de sucursales con código SUNAT, ubigeo y dirección (**RN009**, **RN010**).
   - Modificación de datos de sucursal.
   - Desactivación con validación estricta (**RN015**): impide desactivar si tiene almacenes activos (`almacenRepository.countBySucursalIdAndEstadoTrue > 0`) o series en uso (`serieRepository.countBySucursalIdAndEstadoTrue > 0`).

6. **`SerieService`**:
   - Registro de series por sucursal y tipo de documento (**RN011**, **RN012**).
   - Desactivación de serie (**RN014**).
   - Generación atómica del siguiente correlativo (`obtenerSiguienteCorrelativo`), garantizando que se incremente automáticamente y no se reutilice (**RN013**).

---

### 4.4. Módulo `catalogo`
7. **`CategoriaService`**:
   - CRUD con validación de nombre único (**RN017**).
   - Desactivación controlada.

8. **`UnidadMedidaService`**:
   - CRUD con validación de código único SUNAT (**RN018**).
   - Validación para impedir desactivación si está en uso por productos activos.

9. **`ProductoService`**:
   - Registro de artículo técnico con código SKU único (**RN016**), categoría (**RN017**) y unidad base (**RN018**).
   - Gestión de presentaciones comerciales con factor de conversión a la unidad base (**RN019**, **RN020**).
   - Las existencias y cálculos se realizan exclusivamente sobre la unidad base (**RN021**, **RN022**).
   - Desactivación de presentaciones (**RN024**) y de productos.
   - Consulta de catálogo con cálculo en tiempo real de stock disponible (`stockFisico - stockReservado - stockRevision`).
   - Verificación de alertas automáticas de bajo stock (**RN085**).

10. **`ProductoProveedorService`**:
    - Asociación producto-proveedor guardando código de proveedor, precio referencial y moneda (**RN025**, **RN026**).

---

### 4.5. Módulo `compras`
11. **`ProveedorService`**:
    - Registro, edición y desactivación de proveedores con control de documento único.

12. **`PedidoService`**:
    - Registro de órdenes de compra con detalle de productos, cantidades, precios pactados y moneda (**RN027**).
    - Modificación y cancelación mientras no exista una compra asociada.

13. **`CompraService`**:
    - Registro de compra directa o asociada a un pedido (**RN028**), validando que un pedido no tenga más de una compra.
    - Sin estado de borrador: la compra se registra confirmada directamente (**RN029**).
    - Validación de distribución entre almacenes (**RN030**, **RN031**): la suma de cantidades asignadas a cada almacén debe ser exactamente igual a la cantidad comprada (**RN032**).
    - **Impacto atómico en inventario**:
      - Incrementa el stock físico del par producto-almacén (**RN033**, **RN039**).
      - Incrementa el stock físico global del producto (**RN044**).
      - Inserta el movimiento de entrada `EN` en el Kardex de cada almacén afectado con saldos resultantes (**RN034**, **RN047**, **RN048**).
      - Conserva el precio real pactado en el detalle (**RN035**).

---

### 4.6. Módulo `ventas`
14. **`ClienteService`**:
    - Registro, consulta y modificación de datos comerciales de clientes.

15. **`ProformaService`**:
    - Creación y edición de proformas mientras estén vigentes con cálculo de subtotal, descuento, IGV y total.
    - Cambio de estado (Aprobada, Rechazada, Expirada).

16. **`VentaService`**:
    - Registro de venta directa o a partir de proforma aprobada (**RN049**, **RN050**).
    - Validación de stock disponible (`stockDisponible >= cantidadSolicitada`).
    - **Reserva Global de Stock**: Al confirmar la venta, incrementa `stockReservado` a nivel global del producto, reduciendo el disponible sin restar aún existencias físicas de ningún almacén (**RN041**, **RN042**, **RN051**, **RN052**, **RN053**).
    - Anulación de venta sin despachos (**RN058**): libera las cantidades reservadas globales (`stockReservado -= cantidad`) sin alterar existencias físicas.
    - Control de estado de despacho: determina si la venta está `PENDIENTE`, `PARCIAL` o `DESPACHADA` en base a `cantidadDespachada` (**RN056**, **RN057**).

---

### 4.7. Módulo `inventario`
17. **`AlmacenService`**:
    - Registro y modificación de almacenes por sucursal identificados por su código (**RN037**, **RN038**).

18. **`InventarioService`**:
    - Consulta de stock físico y stock en revisión por almacén (**RN039**, **RN045**).
    - Registro de **ajustes de inventario** (entrada `EN` o salida `SA` por conteo, merma, etc.):
      - Actualiza `stockFisico` en `ProductoAlmacen` y en `Producto`.
      - Registra el movimiento en el Kardex (**RN046**, **RN047**, **RN048**).
    - Consulta de Kardex cronológico inmutable por producto y almacén.
    - Gestión de productos en revisión por devoluciones (**RN068**–**RN072**): reincorporación al disponible o rechazo definitivo.

---

### 4.8. Módulo `notificaciones`
19. **`NotificacionService`**:
    - Creación y emisión de notificación para uno o varios colaboradores (**RN080**, **RN084**).
    - Generación automática de alerta cuando el stock disponible es menor o igual al mínimo (**RN085**).
    - Consulta de notificaciones con filtro por leídas/no leídas (**RN081**, **RN082**).
    - Marcado manual de notificación como leída con registro de `fechaLectura` (**RN083**).

---

## 5. Estrategia de Creación y Verificación

1. **Paso 1**: Añadir `spring-security-crypto` en `pom.xml` y compilar.
2. **Paso 2**: Implementar los servicios por orden de dependencia (Auditoría $\rightarrow$ Seguridad $\rightarrow$ Empresa $\rightarrow$ Catálogo $\rightarrow$ Inventario $\rightarrow$ Compras $\rightarrow$ Ventas $\rightarrow$ Notificaciones).
3. **Paso 3**: Compilar con `./mvnw test-compile` para certificar que todas las inyecciones de dependencias, tipos y transacciones compilen limpiamente.
4. **Paso 4**: Presentar la entrega de la Capa Service para su revisión y aprobación antes de proceder a la Capa Controller.

