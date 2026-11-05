/*
 YOLAOKA ERP - MODELO INICIAL SQL SERVER
 Fuente: siete diagramas proporcionados por el usuario (05/11/2026).
 Alcance: empresa, sucursales, series, usuarios, permisos, sesiones, auditoria,
 catalogo, proveedores, pedidos, compras, clientes, proformas, ventas,
 almacenes, kardex, notificaciones.
 NO incluye facturas, GRE, notas, traslados ni devoluciones (pendientes).

 Decisiones completadas para obtener SQL ejecutable:
 - UUID -> UNIQUEIDENTIFIER; fechas -> DATETIME2(0); cantidades -> DECIMAL(18,3).
 - Campos sin tipo: tipos razonables propuestos, sujetos a revision.
 - Token se conserva logicamente como campo "token", pero guarda un HASH binario,
   nunca el secreto de sesion en claro.
 - Stock global en productos se mantiene porque asi se definio; debe sincronizarse
   transaccionalmente con productos_almacenes.
 - Las referencias polimorficas de movimientos_inventario no tienen FK directa.
 - La BD se crea si no existe. Las tablas se crean en una BD vacia.
*/
IF DB_ID(N'YolaokaERP') IS NULL
    EXEC(N'CREATE DATABASE [YolaokaERP]');
GO
USE [YolaokaERP];
GO

-- 1. Configuracion de empresa
CREATE TABLE dbo.empresa (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_empresa PRIMARY KEY DEFAULT NEWID(),
 ruc CHAR(11) NOT NULL,
 razon_social NVARCHAR(255) NOT NULL,
 nombre_comercial NVARCHAR(255) NULL,
 direccion_fiscal NVARCHAR(255) NULL,
 ubigeo CHAR(6) NULL,
 departamento NVARCHAR(50) NULL,
 provincia NVARCHAR(50) NULL,
 distrito NVARCHAR(50) NULL,
 telefono VARCHAR(20) NULL,
 email VARCHAR(255) NULL,
 logo NVARCHAR(500) NULL,
 ambiente VARCHAR(30) NULL,
 certificado_path NVARCHAR(500) NULL,
 certificado_password NVARCHAR(1000) NULL, -- solo valor cifrado / referencia a secretos
 certificado_vencimiento DATE NULL,
 sol_usuario NVARCHAR(100) NULL,
 sol_clave NVARCHAR(1000) NULL, -- solo valor cifrado / referencia a secretos
 gre_client_id NVARCHAR(255) NULL,
 gre_client_secret NVARCHAR(1000) NULL, -- solo valor cifrado / referencia a secretos
 creacion DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 modificacion DATETIME2(0) NULL,
 CONSTRAINT UQ_empresa_ruc UNIQUE (ruc)
);
GO
CREATE TABLE dbo.sucursales (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_sucursales PRIMARY KEY DEFAULT NEWID(),
 empresa_id UNIQUEIDENTIFIER NOT NULL,
 codigo_establecimiento VARCHAR(12) NOT NULL,
 nombre NVARCHAR(100) NOT NULL,
 direccion NVARCHAR(255) NULL,
 ubigeo CHAR(6) NULL,
 departamento NVARCHAR(50) NULL,
 provincia NVARCHAR(50) NULL,
 distrito NVARCHAR(50) NULL,
 telefono VARCHAR(20) NULL,
 email VARCHAR(255) NULL,
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT FK_sucursales_empresa FOREIGN KEY (empresa_id) REFERENCES dbo.empresa(id),
 CONSTRAINT UQ_sucursales_empresa_codigo UNIQUE (empresa_id, codigo_establecimiento)
);
GO
CREATE TABLE dbo.series (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_series PRIMARY KEY DEFAULT NEWID(),
 sucursal_id UNIQUEIDENTIFIER NOT NULL,
 tipo_documento VARCHAR(30) NOT NULL,
 serie VARCHAR(12) NOT NULL,
 estado BIT NOT NULL DEFAULT 1,
 ultimo_correlativo BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT FK_series_sucursal FOREIGN KEY (sucursal_id) REFERENCES dbo.sucursales(id),
 CONSTRAINT UQ_series_sucursal_tipo_serie UNIQUE (sucursal_id, tipo_documento, serie),
 CONSTRAINT CK_series_correlativo CHECK (ultimo_correlativo >= 0)
);
GO

-- 2. Usuarios y seguridad
CREATE TABLE dbo.usuarios (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_usuarios PRIMARY KEY DEFAULT NEWID(),
 sucursal_id UNIQUEIDENTIFIER NOT NULL,
 nombre NVARCHAR(50) NOT NULL,
 apellido NVARCHAR(50) NOT NULL,
 correo VARCHAR(255) NOT NULL,
 password_hash VARCHAR(255) NOT NULL,
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT FK_usuarios_sucursal FOREIGN KEY (sucursal_id) REFERENCES dbo.sucursales(id),
 CONSTRAINT UQ_usuarios_correo UNIQUE (correo)
);
GO
CREATE TABLE dbo.permisos (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_permisos PRIMARY KEY DEFAULT NEWID(),
 nombre VARCHAR(50) NOT NULL,
 descripcion VARCHAR(255) NULL,
 CONSTRAINT UQ_permisos_nombre UNIQUE (nombre)
);
GO
CREATE TABLE dbo.usuarios_permisos (
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 permiso_id UNIQUEIDENTIFIER NOT NULL,
 CONSTRAINT PK_usuarios_permisos PRIMARY KEY (usuario_id, permiso_id),
 CONSTRAINT FK_up_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT FK_up_permiso FOREIGN KEY (permiso_id) REFERENCES dbo.permisos(id)
);
GO
CREATE TABLE dbo.sesiones (
 id_sesion UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_sesiones PRIMARY KEY DEFAULT NEWID(),
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 token VARBINARY(32) NOT NULL, -- SHA-256 de un token opaco; NO guardar token en claro
 fecha_inicio DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 fecha_vencimiento DATETIME2(0) NOT NULL,
 ip VARCHAR(45) NULL,
 user_agent NVARCHAR(1024) NULL,
 estado BIT NOT NULL DEFAULT 1,
 ultima_actividad DATETIME2(0) NULL,
 CONSTRAINT FK_sesiones_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT UQ_sesiones_token UNIQUE (token),
 CONSTRAINT CK_sesiones_fechas CHECK (fecha_vencimiento > fecha_inicio)
);
GO
CREATE TABLE dbo.auditorias_eventos (
 id_auditoria UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_auditorias_eventos PRIMARY KEY DEFAULT NEWID(),
 usuario_id UNIQUEIDENTIFIER NULL,
 sesion_id UNIQUEIDENTIFIER NULL,
 modulo VARCHAR(50) NOT NULL,
 accion VARCHAR(50) NOT NULL,
 entidad VARCHAR(100) NOT NULL,
 entidad_id VARCHAR(100) NULL,
 fecha DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 descripcion NVARCHAR(500) NULL,
 CONSTRAINT FK_auditoria_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT FK_auditoria_sesion FOREIGN KEY (sesion_id) REFERENCES dbo.sesiones(id_sesion)
);
GO

-- 3. Catalogo y proveedores
CREATE TABLE dbo.categorias (
 id INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_categorias PRIMARY KEY,
 nombre VARCHAR(25) NOT NULL,
 descripcion VARCHAR(255) NULL,
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT UQ_categorias_nombre UNIQUE (nombre)
);
GO
CREATE TABLE dbo.unidades_medidas (
 id INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_unidades_medidas PRIMARY KEY,
 nombre VARCHAR(50) NOT NULL,
 codigo VARCHAR(10) NOT NULL,
 CONSTRAINT UQ_unidades_medidas_codigo UNIQUE (codigo)
);
GO
CREATE TABLE dbo.proveedores (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_proveedores PRIMARY KEY DEFAULT NEWID(),
 tipo_documento VARCHAR(11) NULL,
 numero_documento VARCHAR(25) NULL,
 razon_social NVARCHAR(255) NOT NULL,
 correo_electronico VARCHAR(255) NULL,
 nombre_comercial NVARCHAR(255) NULL,
 telefono VARCHAR(15) NULL,
 pais VARCHAR(25) NULL,
 direccion NVARCHAR(255) NULL,
 estado BIT NOT NULL DEFAULT 1,
 contacto NVARCHAR(150) NULL,
 CONSTRAINT UQ_proveedores_documento UNIQUE (tipo_documento, numero_documento)
);
GO
CREATE TABLE dbo.productos (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_productos PRIMARY KEY DEFAULT NEWID(),
 categoria_id INT NOT NULL,
 nombre NVARCHAR(100) NOT NULL,
 codigo_producto VARCHAR(8) NOT NULL,
 peso_unitario DECIMAL(18,3) NULL,
 precio_unitario_venta DECIMAL(10,2) NULL,
 unidad_medida_id INT NOT NULL,
 stock_minimo DECIMAL(18,3) NOT NULL DEFAULT 0,
 stock_fisico DECIMAL(18,3) NOT NULL DEFAULT 0,
 stock_reservado DECIMAL(18,3) NOT NULL DEFAULT 0,
 stock_revision DECIMAL(18,3) NOT NULL DEFAULT 0,
 stock_disponible AS (stock_fisico - stock_reservado - stock_revision),
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT FK_productos_categoria FOREIGN KEY (categoria_id) REFERENCES dbo.categorias(id),
 CONSTRAINT FK_productos_unidad FOREIGN KEY (unidad_medida_id) REFERENCES dbo.unidades_medidas(id),
 CONSTRAINT UQ_productos_codigo UNIQUE (codigo_producto),
 CONSTRAINT CK_productos_stock CHECK (stock_minimo >= 0 AND stock_fisico >= 0 AND stock_reservado >= 0 AND stock_revision >= 0 AND stock_fisico >= stock_reservado + stock_revision),
 CONSTRAINT CK_productos_precio CHECK (precio_unitario_venta IS NULL OR precio_unitario_venta >= 0)
);
GO
CREATE TABLE dbo.productos_presentaciones (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_productos_presentaciones PRIMARY KEY DEFAULT NEWID(),
 producto_id UNIQUEIDENTIFIER NOT NULL,
 nombre VARCHAR(100) NOT NULL,
 cantidad_presentacion DECIMAL(10,3) NOT NULL,
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT FK_presentaciones_producto FOREIGN KEY (producto_id) REFERENCES dbo.productos(id),
 CONSTRAINT UQ_presentaciones_producto_nombre UNIQUE (producto_id, nombre),
 CONSTRAINT CK_presentaciones_cantidad CHECK (cantidad_presentacion > 0)
);
GO
CREATE TABLE dbo.productos_proveedor (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_productos_proveedor PRIMARY KEY DEFAULT NEWID(),
 producto_id UNIQUEIDENTIFIER NOT NULL,
 proveedor_id UNIQUEIDENTIFIER NOT NULL,
 precio_referencial DECIMAL(18,4) NULL,
 codigo_proveedor VARCHAR(50) NULL,
 moneda CHAR(3) NULL,
 CONSTRAINT FK_prodproveedor_producto FOREIGN KEY (producto_id) REFERENCES dbo.productos(id),
 CONSTRAINT FK_prodproveedor_proveedor FOREIGN KEY (proveedor_id) REFERENCES dbo.proveedores(id),
 CONSTRAINT UQ_prodproveedor_par UNIQUE (producto_id, proveedor_id),
 CONSTRAINT CK_prodproveedor_precio CHECK (precio_referencial IS NULL OR precio_referencial >= 0)
);
GO

-- 4. Clientes, proformas y ventas
CREATE TABLE dbo.clientes (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_clientes PRIMARY KEY DEFAULT NEWID(),
 ruc VARCHAR(11) NOT NULL,
 razon_social NVARCHAR(255) NOT NULL,
 correo_electronico VARCHAR(255) NULL,
 telefono VARCHAR(12) NULL,
 ubigeo VARCHAR(6) NULL,
 departamento VARCHAR(50) NULL,
 provincia VARCHAR(50) NULL,
 distrito VARCHAR(50) NULL,
 direccion NVARCHAR(255) NULL,
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT UQ_clientes_ruc UNIQUE (ruc)
);
GO
CREATE TABLE dbo.proformas (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_proformas PRIMARY KEY DEFAULT NEWID(),
 cliente_id UNIQUEIDENTIFIER NOT NULL,
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 serie VARCHAR(12) NULL,
 numero_correlativo VARCHAR(20) NULL,
 fecha_proforma DATE NOT NULL,
 fecha_vencimiento DATE NULL,
 subtotal DECIMAL(10,2) NOT NULL DEFAULT 0,
 descuento DECIMAL(10,2) NOT NULL DEFAULT 0,
 otros_cargos DECIMAL(10,2) NOT NULL DEFAULT 0,
 igv DECIMAL(10,2) NOT NULL DEFAULT 0,
 importe_total DECIMAL(10,2) NOT NULL DEFAULT 0,
 estado VARCHAR(20) NOT NULL,
 observaciones VARCHAR(255) NULL,
 CONSTRAINT FK_proformas_cliente FOREIGN KEY (cliente_id) REFERENCES dbo.clientes(id),
 CONSTRAINT FK_proformas_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT CK_proformas_vencimiento CHECK (fecha_vencimiento IS NULL OR fecha_vencimiento >= fecha_proforma)
);
GO
CREATE TABLE dbo.detalles_proforma (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_detalles_proforma PRIMARY KEY DEFAULT NEWID(),
 proforma_id UNIQUEIDENTIFIER NOT NULL,
 producto_id UNIQUEIDENTIFIER NOT NULL,
 cantidad DECIMAL(18,3) NOT NULL,
 precio_unitario DECIMAL(10,2) NOT NULL,
 descuento DECIMAL(10,2) NOT NULL DEFAULT 0,
 tipo_afeccion CHAR(2) NULL, -- nombre tal como aparece en el diagrama
 igv DECIMAL(10,2) NOT NULL DEFAULT 0,
 total DECIMAL(10,2) NOT NULL,
 CONSTRAINT FK_detproforma_proforma FOREIGN KEY (proforma_id) REFERENCES dbo.proformas(id),
 CONSTRAINT FK_detproforma_producto FOREIGN KEY (producto_id) REFERENCES dbo.productos(id),
 CONSTRAINT CK_detproforma_cantidad CHECK (cantidad > 0)
);
GO
CREATE TABLE dbo.ventas (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_ventas PRIMARY KEY DEFAULT NEWID(),
 numero_venta VARCHAR(20) NOT NULL,
 cliente_id UNIQUEIDENTIFIER NOT NULL,
 proforma_id UNIQUEIDENTIFIER NULL,
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 fecha_venta DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 subtotal DECIMAL(10,2) NOT NULL DEFAULT 0,
 descuento DECIMAL(10,2) NOT NULL DEFAULT 0,
 otros_cargos DECIMAL(10,2) NOT NULL DEFAULT 0,
 igv DECIMAL(10,2) NOT NULL DEFAULT 0,
 importe_total DECIMAL(10,2) NOT NULL DEFAULT 0,
 forma_pago VARCHAR(30) NULL,
 estado VARCHAR(20) NOT NULL,
 CONSTRAINT UQ_ventas_numero UNIQUE (numero_venta),
 CONSTRAINT FK_ventas_cliente FOREIGN KEY (cliente_id) REFERENCES dbo.clientes(id),
 CONSTRAINT FK_ventas_proforma FOREIGN KEY (proforma_id) REFERENCES dbo.proformas(id),
 CONSTRAINT FK_ventas_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id)
);
GO
CREATE TABLE dbo.detalles_ventas (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_detalles_ventas PRIMARY KEY DEFAULT NEWID(),
 venta_id UNIQUEIDENTIFIER NOT NULL,
 producto_id UNIQUEIDENTIFIER NOT NULL,
 cantidad DECIMAL(18,3) NOT NULL,
 precio_unitario DECIMAL(10,2) NOT NULL,
 descuento DECIMAL(10,2) NOT NULL DEFAULT 0,
 tipo_afeccion CHAR(2) NULL, -- nombre tal como aparece en el diagrama
 igv DECIMAL(10,2) NOT NULL DEFAULT 0,
 total DECIMAL(10,2) NOT NULL,
 cantidad_despachada DECIMAL(18,3) NOT NULL DEFAULT 0,
 CONSTRAINT FK_detventas_venta FOREIGN KEY (venta_id) REFERENCES dbo.ventas(id),
 CONSTRAINT FK_detventas_producto FOREIGN KEY (producto_id) REFERENCES dbo.productos(id),
 CONSTRAINT CK_detventas_cantidades CHECK (cantidad > 0 AND cantidad_despachada >= 0 AND cantidad_despachada <= cantidad)
);
GO

-- 5. Pedidos de compra y compras
CREATE TABLE dbo.pedidos (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_pedidos PRIMARY KEY DEFAULT NEWID(),
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 proveedor_id UNIQUEIDENTIFIER NOT NULL,
 serie VARCHAR(12) NULL,
 correlativo VARCHAR(20) NULL,
 fecha_registro DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 moneda CHAR(3) NOT NULL,
 subtotal DECIMAL(10,2) NOT NULL DEFAULT 0,
 descuentos DECIMAL(10,2) NOT NULL DEFAULT 0,
 otros_cargos DECIMAL(10,2) NOT NULL DEFAULT 0,
 igv DECIMAL(10,2) NOT NULL DEFAULT 0,
 importe_total DECIMAL(10,2) NOT NULL DEFAULT 0,
 fecha_estimada DATE NULL,
 estado VARCHAR(20) NOT NULL,
 CONSTRAINT FK_pedidos_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT FK_pedidos_proveedor FOREIGN KEY (proveedor_id) REFERENCES dbo.proveedores(id)
);
GO
CREATE TABLE dbo.detalles_pedido (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_detalles_pedido PRIMARY KEY DEFAULT NEWID(),
 producto_proveedor_id UNIQUEIDENTIFIER NOT NULL,
 producto_presentacion_id UNIQUEIDENTIFIER NULL,
 pedido_id UNIQUEIDENTIFIER NOT NULL,
 cantidad DECIMAL(18,3) NOT NULL,
 precio_unitario DECIMAL(10,2) NOT NULL,
 descuento DECIMAL(10,2) NOT NULL DEFAULT 0,
 total DECIMAL(10,2) NOT NULL,
 CONSTRAINT FK_detpedido_prodproveedor FOREIGN KEY (producto_proveedor_id) REFERENCES dbo.productos_proveedor(id),
 CONSTRAINT FK_detpedido_presentacion FOREIGN KEY (producto_presentacion_id) REFERENCES dbo.productos_presentaciones(id),
 CONSTRAINT FK_detpedido_pedido FOREIGN KEY (pedido_id) REFERENCES dbo.pedidos(id),
 CONSTRAINT CK_detpedido_cantidad CHECK (cantidad > 0)
);
GO
CREATE TABLE dbo.compras (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_compras PRIMARY KEY DEFAULT NEWID(),
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 pedido_id UNIQUEIDENTIFIER NULL,
 proveedor_id UNIQUEIDENTIFIER NOT NULL,
 fecha_registro DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 moneda CHAR(3) NOT NULL,
 subtotal DECIMAL(10,2) NOT NULL DEFAULT 0,
 otros_cargos DECIMAL(10,2) NOT NULL DEFAULT 0,
 descuentos DECIMAL(10,2) NOT NULL DEFAULT 0,
 igv DECIMAL(10,2) NOT NULL DEFAULT 0,
 importe_total DECIMAL(10,2) NOT NULL DEFAULT 0,
 CONSTRAINT FK_compras_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT FK_compras_pedido FOREIGN KEY (pedido_id) REFERENCES dbo.pedidos(id),
 CONSTRAINT FK_compras_proveedor FOREIGN KEY (proveedor_id) REFERENCES dbo.proveedores(id)
);
GO
-- Una compra por pedido como maximo, pero compras directas sin pedido permitidas
CREATE UNIQUE INDEX UX_compras_pedido_id_no_null ON dbo.compras(pedido_id) WHERE pedido_id IS NOT NULL;
GO
CREATE TABLE dbo.detalles_compra (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_detalles_compra PRIMARY KEY DEFAULT NEWID(),
 producto_proveedor_id UNIQUEIDENTIFIER NOT NULL,
 producto_presentacion_id UNIQUEIDENTIFIER NULL,
 compra_id UNIQUEIDENTIFIER NOT NULL,
 cantidad DECIMAL(18,3) NOT NULL,
 precio_unitario DECIMAL(10,2) NOT NULL,
 descuento DECIMAL(10,2) NOT NULL DEFAULT 0,
 total DECIMAL(10,2) NOT NULL,
 CONSTRAINT FK_detcompra_prodproveedor FOREIGN KEY (producto_proveedor_id) REFERENCES dbo.productos_proveedor(id),
 CONSTRAINT FK_detcompra_presentacion FOREIGN KEY (producto_presentacion_id) REFERENCES dbo.productos_presentaciones(id),
 CONSTRAINT FK_detcompra_compra FOREIGN KEY (compra_id) REFERENCES dbo.compras(id),
 CONSTRAINT CK_detcompra_cantidad CHECK (cantidad > 0)
);
GO

-- 6. Almacenes / Kardex por producto-almacen
CREATE TABLE dbo.almacenes (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_almacenes PRIMARY KEY DEFAULT NEWID(),
 sucursal_id UNIQUEIDENTIFIER NOT NULL,
 responsable_id UNIQUEIDENTIFIER NULL,
 codigo VARCHAR(8) NOT NULL,
 ubicacion NVARCHAR(100) NULL,
 ubigeo CHAR(6) NULL,
 departamento NVARCHAR(50) NULL,
 provincia NVARCHAR(50) NULL,
 distrito NVARCHAR(50) NULL,
 estado BIT NOT NULL DEFAULT 1,
 CONSTRAINT FK_almacenes_sucursal FOREIGN KEY (sucursal_id) REFERENCES dbo.sucursales(id),
 CONSTRAINT FK_almacenes_responsable FOREIGN KEY (responsable_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT UQ_almacenes_sucursal_codigo UNIQUE (sucursal_id, codigo)
);
GO
CREATE TABLE dbo.productos_almacenes (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_productos_almacenes PRIMARY KEY DEFAULT NEWID(),
 almacen_id UNIQUEIDENTIFIER NOT NULL,
 producto_id UNIQUEIDENTIFIER NOT NULL,
 stock_fisico DECIMAL(18,3) NOT NULL DEFAULT 0,
 stock_revision DECIMAL(18,3) NOT NULL DEFAULT 0,
 CONSTRAINT FK_pa_almacen FOREIGN KEY (almacen_id) REFERENCES dbo.almacenes(id),
 CONSTRAINT FK_pa_producto FOREIGN KEY (producto_id) REFERENCES dbo.productos(id),
 CONSTRAINT UQ_pa_almacen_producto UNIQUE (almacen_id, producto_id),
 CONSTRAINT CK_pa_stock CHECK (stock_fisico >= 0 AND stock_revision >= 0 AND stock_revision <= stock_fisico)
);
GO
CREATE TABLE dbo.movimientos_inventario (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_movimientos_inventario PRIMARY KEY DEFAULT NEWID(),
 producto_almacen_id UNIQUEIDENTIFIER NOT NULL,
 usuario_id UNIQUEIDENTIFIER NULL,
 fecha_movimiento DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 tipo CHAR(2) NOT NULL, -- EN = entrada; SA = salida
 origen_tipo VARCHAR(30) NOT NULL, -- COMPRA, GRE, AJUSTE, DEVOLUCION, etc.
 documento_origen_id UNIQUEIDENTIFIER NULL, -- origen polimorfico, validado en aplicacion
 stock_inicial DECIMAL(18,3) NOT NULL,
 cantidad DECIMAL(18,3) NOT NULL,
 stock_resultante DECIMAL(18,3) NOT NULL,
 descripcion NVARCHAR(500) NULL,
 CONSTRAINT FK_movinv_pa FOREIGN KEY (producto_almacen_id) REFERENCES dbo.productos_almacenes(id),
 CONSTRAINT FK_movinv_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT CK_movinv_tipo CHECK (tipo IN ('EN','SA')),
 CONSTRAINT CK_movinv_cantidad CHECK (cantidad > 0),
 CONSTRAINT CK_movinv_stock CHECK (stock_inicial >= 0 AND stock_resultante >= 0),
 CONSTRAINT CK_movinv_calculo CHECK (
   (tipo='EN' AND stock_resultante=stock_inicial+cantidad)
   OR (tipo='SA' AND stock_resultante=stock_inicial-cantidad)
 )
);
GO

-- 7. Notificaciones
CREATE TABLE dbo.notificaciones (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_notificaciones PRIMARY KEY DEFAULT NEWID(),
 titulo VARCHAR(50) NOT NULL,
 descripcion VARCHAR(255) NULL,
 fecha_notificacion DATETIME2(0) NOT NULL DEFAULT SYSUTCDATETIME(),
 tipo CHAR(2) NOT NULL
);
GO
CREATE TABLE dbo.notificaciones_usuarios (
 id UNIQUEIDENTIFIER NOT NULL CONSTRAINT PK_notificaciones_usuarios PRIMARY KEY DEFAULT NEWID(),
 notificacion_id UNIQUEIDENTIFIER NOT NULL,
 usuario_id UNIQUEIDENTIFIER NOT NULL,
 leida BIT NOT NULL DEFAULT 0,
 fecha_lectura DATETIME2(0) NULL,
 CONSTRAINT FK_nu_notificacion FOREIGN KEY (notificacion_id) REFERENCES dbo.notificaciones(id),
 CONSTRAINT FK_nu_usuario FOREIGN KEY (usuario_id) REFERENCES dbo.usuarios(id),
 CONSTRAINT UQ_nu_notificacion_usuario UNIQUE (notificacion_id, usuario_id),
 CONSTRAINT CK_nu_lectura CHECK ((leida=0 AND fecha_lectura IS NULL) OR (leida=1 AND fecha_lectura IS NOT NULL))
);
GO

-- Indices para FK y consultas frecuentes (revisables segun uso real)
CREATE INDEX IX_productos_almacenes_producto ON dbo.productos_almacenes(producto_id);
CREATE INDEX IX_movimientos_producto_fecha ON dbo.movimientos_inventario(producto_almacen_id, fecha_movimiento);
CREATE INDEX IX_ventas_cliente_fecha ON dbo.ventas(cliente_id, fecha_venta);
CREATE INDEX IX_detalles_ventas_venta ON dbo.detalles_ventas(venta_id);
CREATE INDEX IX_detalles_compra_compra ON dbo.detalles_compra(compra_id);
CREATE INDEX IX_detalles_pedido_pedido ON dbo.detalles_pedido(pedido_id);
CREATE INDEX IX_detalles_proforma_proforma ON dbo.detalles_proforma(proforma_id);
CREATE INDEX IX_notificaciones_usuarios_usuario ON dbo.notificaciones_usuarios(usuario_id, leida);
CREATE INDEX IX_auditorias_usuario_fecha ON dbo.auditorias_eventos(usuario_id, fecha);
GO

/* REVISIONES PENDIENTES ANTES DE PRODUCCION:
 1. productos.stock_fisico / stock_revision = SUM(productos_almacenes) y
    productos.stock_reservado = ventas activas pendientes: transacciones de negocio.
 2. ventas.proforma_id y ventas.cliente_id deben corresponder al mismo cliente.
 3. productos_proveedor y productos_presentaciones elegidos en cada detalle de
    compra/pedido deben corresponder al mismo producto y al proveedor de cabecera.
 4. Venta: cantidad_despachada debe actualizarse solo por salidas GRE validas.
 5. Compra: distribuir 100% de cada linea entre almacenes al confirmar, registrar
    kardex y saldos juntos. No se persisten compras en borrador.
 6. movimientos_inventario documento_origen_id es referencia polimorfica sin FK;
    requiere validaciones contra el detalle de origen e idempotencia.
 7. Campos de afectacion, moneda y numeracion sujetos a normas de emision vigentes.
 8. Secretos: no guardar plaintext, usar vault / cifrado administrado.
 9. sesion.token VARBINARY(32) corresponde a HASH SHA-256 de token opaco aleatorio.
 10. La tabla auditorias_eventos conserva el alcance basico del diagrama, no before/after.
*/
GO
PRINT N'Modelo inicial YolaokaERP creado correctamente.';
GO
