# V7 de seguridad multisucursal

## Alcance de la API

| Rutas | Autoridad | Alcance |
|---|---|---|
| `GET /api/sucursal/listarTodo`, `/buscar/{id}`, `/listarPorEmpresa/{empresaId}` | `EMPRESA` o `USUARIOS` | Sucursales de la empresa del usuario autenticado |
| `GET /api/sucursal/listarActivas` | `EMPRESA`, `USUARIOS`, `COMPRAS`, `VENTAS` o `ALMACENES` | Sucursales activas de la empresa con `EMPRESA` o `USUARIOS`. Solo la sucursal propia con autoridades exclusivamente operativas |
| Mutaciones de sucursales, almacenes y series | `EMPRESA` | Empresa, con las reglas de activación, stock y series de cada sucursal |
| `GET /api/almacen/administracion` | `EMPRESA` | Almacenes de la empresa. Filtros opcionales `sucursalId` (UUID) y `estado` (`true` o `false`) |
| `GET /api/almacen/administracion/{id}` | `EMPRESA` | Detalle de un almacén de la empresa |
| `GET /api/almacen/listarTodo`, `/buscar/{id}`, `/listarPorSucursal/{sucursalId}`, `/listarActivos` | `EMPRESA`, `ALMACENES`, `COMPRAS` o `VENTAS` | Sucursal propia |
| `GET /api/serie/listarPorSucursal/{sucursalId}`, `/buscar/{id}` | `EMPRESA` | Series de la empresa |
| `GET /api/serie/listarActivasPorTipo/{sucursalId}` y emisión de documentos | Autoridades operativas existentes por tipo | Sucursal propia |
| `/api/usuario/*` y `/api/rol/*` | `USUARIOS` | Usuarios de la empresa y catálogo global de roles de la instalación. La delegación condiciona las mutaciones sensibles y la consulta de sesiones |
| `GET /api/auditoria/listar` | `USUARIOS` | Eventos de las sucursales de la empresa, según la sucursal registrada en cada evento. Los eventos sin sucursal quedan excluidos |
| `POST /api/notificaciones/emitir` | `USUARIOS` y catálogo completo | Destinatarios activos con `NOTIFICACIONES` de la sucursal propia |
| Stock, ajustes, Kardex, compras, pedidos, ventas, proformas, comprobantes, notas, GRE, devoluciones, traslados y descargas | Autoridades operativas existentes | Sucursal propia. Origen y destino de traslados en esa misma sucursal |

Las nuevas lecturas de almacenes devuelven el mismo `AlmacenResponse` que las lecturas operativas. El listado responde `200` con un arreglo y el detalle responde `200` con un objeto. La ausencia de una sesión válida devuelve `401`. La falta de autoridad o delegación devuelve `403`. Las referencias inexistentes o fuera de alcance devuelven `404`. Se conservan los errores de negocio y los contratos de éxito de las operaciones existentes.

## Integración pendiente con el frontend

- Usar `/api/sucursal/listarActivas` para seleccionar sucursales de altas y asignaciones administrativas. En pantallas operativas con cuentas que también tienen `EMPRESA` o `USUARIOS`, usar el `sucursalId` de `/api/auth/me` para fijar la sucursal de trabajo.
- En la pantalla administrativa de almacenes, usar `GET /api/almacen/administracion?sucursalId={id}&estado=true` para listar activos de una sucursal y `GET /api/almacen/administracion/{id}` para abrir el detalle. Omitir ambos filtros para listar toda la empresa. Mantener las llamadas de los formularios comerciales en las rutas operativas. Cargar responsables activos de la sucursal del almacén cuando la pantalla tenga acceso a ese selector. El backend comprueba que el responsable esté activo y pertenezca a la sucursal del almacén.
- En crear usuario, almacén o serie, enviar el `sucursalId` elegido. Si se omite, se usa la sucursal del actor. En editar usuario, omitirlo conserva la sucursal del usuario editado. Al sustituir una serie, se usa la sucursal de la serie anterior. Un ID explícito debe coincidir con ella.
- Mostrar acciones según módulos. Para notificaciones manuales, el rol debe incluir todo el catálogo, además de `USUARIOS`. El backend aplica la autorización y la delegación aunque una acción figure en pantalla.
- Ante un `401` tras cambio de contraseña, desactivación o reasignación de sucursal, solicitar un nuevo inicio de sesión. Los cambios de rol o módulos conservan la sesión y surten efecto en la siguiente petición. `/api/auth/me` devuelve módulos y sucursal vigentes.

Un usuario que cambia de sucursal queda desvinculado como responsable de sus almacenes de origen en la misma transacción. La asignación de un nuevo responsable se hace desde la administración de almacenes. La desactivación de un almacén rechaza existencias físicas o en revisión.

## Verificación previa a una publicación

Ejecutar este `SELECT` de solo lectura. Cada empresa debe tener al menos un administrador efectivo en una sucursal activa y los siete módulos base presentes. El cálculo incluye cualquier módulo adicional que ya exista en el catálogo. Para la instalación actual, comprobar también que el arreglo de sucursales activas incluya `0000` y `0001`.

```sql
WITH catalogo AS (
    SELECT count(*) AS total,
           count(*) FILTER (WHERE codigo IN (
               'ALMACENES', 'COMPRAS', 'EMPRESA', 'NOTIFICACIONES', 'PRODUCTOS', 'USUARIOS', 'VENTAS'
           )) AS modulos_base
    FROM dbo.modulos
),
roles_completos AS (
    SELECT r.id
    FROM dbo.roles r
    WHERE (SELECT total FROM catalogo) > 0
      AND NOT EXISTS (
          SELECT 1 FROM dbo.modulos m
          WHERE NOT EXISTS (
              SELECT 1 FROM dbo.roles_modulos rm
              WHERE rm.id_rol = r.id AND rm.id_modulo = m.id
          )
      )
),
administradores_por_empresa AS (
    SELECT s.empresa_id, count(*) AS total
    FROM dbo.usuarios u
    JOIN dbo.sucursales s ON s.id = u.sucursal_id
    JOIN roles_completos r ON r.id = u.rol_id
    WHERE u.estado AND s.estado
    GROUP BY s.empresa_id
),
sucursales_activas AS (
    SELECT empresa_id, array_agg(codigo_establecimiento ORDER BY codigo_establecimiento) AS codigos
    FROM dbo.sucursales
    WHERE estado
    GROUP BY empresa_id
)
SELECT e.id AS empresa_id,
       c.total AS modulos_catalogo,
       c.modulos_base,
       (SELECT count(*) FROM roles_completos) AS roles_completos,
       coalesce(a.total, 0) AS administradores_efectivos,
       coalesce(s.codigos, ARRAY[]::varchar[]) AS sucursales_activas
FROM dbo.empresa e
CROSS JOIN catalogo c
LEFT JOIN administradores_por_empresa a ON a.empresa_id = e.id
LEFT JOIN sucursales_activas s ON s.empresa_id = e.id;
```

Con usuarios existentes y sin administrador efectivo, la aplicación arranca con una advertencia. Antes de publicar, el responsable autorizado de la base de datos debe identificar una cuenta de recuperación designada, comprobar que esté activa en una sucursal activa y restaurar su acceso mediante un rol dedicado que abarque el catálogo completo. Aplicar la recuperación en una transacción aprobada, verificar el `SELECT` y comprobar el inicio de sesión de la cuenta recuperada. En una ampliación del catálogo, la migración correspondiente debe preservar al menos una cuenta administrativa designada con todos los módulos y revisar previamente el alcance de cualquier rol compartido que se amplíe.

## Verificación manual y reversión

1. Con `EMPRESA` o `USUARIOS`, comprobar `0000` y `0001` en `GET /api/sucursal/listarTodo`. Con una cuenta que solo tenga `VENTAS`, verificar `403` en ese listado y confirmar que `/listarActivas` devuelve su única sucursal.
2. Desde A y con `EMPRESA`, consultar un almacén de B en `/api/almacen/administracion/{id}`. Desde la misma sesión, comprobar `404` en `/api/almacen/buscar/{id}` y en el stock de ese almacén. Verificar en una base de prueba que un código de almacén se pueda usar en A y B, y que un duplicado dentro de B devuelva `409`.
3. En una base de prueba, reasignar a B una cuenta de prueba y comprobar que su token previo devuelve `401` y que el siguiente inicio de sesión devuelve B. Cambiar después sus módulos y comprobar que el token sigue vigente con sus nuevas autoridades.
4. Configurar una serie en B desde A y verificar que las consultas operativas de series desde A rechazan B. Confirmar el aislamiento de inventario, documentos y descargas con una cuenta que tenga el catálogo completo.
5. Antes de una reversión, conservar respaldo de la base. V7 reemplaza la unicidad global de `almacenes.codigo` por unicidad en `(sucursal_id, codigo)`. La V7 se deja aplicada al revertir solo el binario. Volver a la unicidad global requeriría una migración de reversión y reconciliar antes los códigos repetidos entre sucursales. Las migraciones V1–V6 y la columna legada `roles.es_administrador` se conservan.

## Archivos de la entrega

| Área | Archivos |
|---|---|
| Seguridad, sesiones y arranque | `PoliticaPrivilegiosService.java`, `UsuarioActualService.java`, `UsuarioService.java`, `RolService.java`, `AuthService.java`, `ConfiguracionInicial.java`, `Usuario.java`, `Rol.java`, `UsuarioRepository.java`, `RolRepository.java`, `CrearRolRequest.java` y `ActualizarRolRequest.java` |
| Empresa e inventario | `EmpresaRepository.java`, `SucursalController.java`, `SucursalService.java`, `SucursalRepository.java`, `AlmacenController.java`, `AlmacenService.java`, `AlmacenRepository.java`, `SerieService.java` y `SerieRepository.java` |
| Auditoría y notificaciones | `AuditoriaController.java`, `AuditoriaService.java`, `AuditoriaEventoRepository.java` y `NotificacionService.java` |
| Migración y pruebas | `V7__codigo_almacen_por_sucursal.sql`, `AdministracionMultisucursalErpTest.java`, `AislamientoSucursalesErpTest.java`, `BootstrapPrivilegiosErpTest.java` y `PostgreSqlEsquemaErpTest.java` |
| Documentación | `docs/v7-seguridad-multisucursal.md` y la excepción para ese archivo en `.gitignore` |
