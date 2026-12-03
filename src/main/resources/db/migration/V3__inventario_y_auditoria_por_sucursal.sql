-- Historical cross-branch links were legal in the previous version. Do not silently
-- reinterpret them or expose a different branch's documents under the new policy.
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM dbo.compras c JOIN dbo.series cs ON cs.id=c.serie_id JOIN dbo.pedidos p ON p.id=c.pedido_id JOIN dbo.series ps ON ps.id=p.serie_id WHERE cs.sucursal_id<>ps.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.movimientos_inventario m JOIN dbo.compras c ON m.origen_tipo='COMPRA' AND m.documento_origen_id=c.id JOIN dbo.series cs ON cs.id=c.serie_id JOIN dbo.productos_almacenes pa ON pa.id=m.producto_almacen_id JOIN dbo.almacenes a ON a.id=pa.almacen_id WHERE cs.sucursal_id<>a.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.ventas v JOIN dbo.series vs ON vs.id=v.serie_id JOIN dbo.proformas p ON p.id=v.proforma_id JOIN dbo.series ps ON ps.id=p.serie_id WHERE vs.sucursal_id<>ps.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.traslados t JOIN dbo.series ts ON ts.id=t.serie_id JOIN dbo.almacenes a ON a.id=t.almacen_origen_id JOIN dbo.almacenes b ON b.id=t.almacen_destino_id WHERE ts.sucursal_id<>a.sucursal_id OR a.sucursal_id<>b.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.guias_remision g JOIN dbo.series gs ON gs.id=g.serie_id JOIN dbo.almacenes a ON a.id=g.almacen_origen_id WHERE gs.sucursal_id<>a.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.guias_remision g JOIN dbo.series gs ON gs.id=g.serie_id JOIN dbo.ventas v ON v.id=g.venta_id JOIN dbo.series vs ON vs.id=v.serie_id WHERE gs.sucursal_id<>vs.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.guias_remision g JOIN dbo.series gs ON gs.id=g.serie_id JOIN dbo.traslados t ON t.id=g.traslado_id JOIN dbo.series ts ON ts.id=t.serie_id WHERE gs.sucursal_id<>ts.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.devoluciones d JOIN dbo.series ds ON ds.id=d.serie_id JOIN dbo.almacenes a ON a.id=d.almacen_id JOIN dbo.ventas v ON v.id=d.venta_id JOIN dbo.series vs ON vs.id=v.serie_id WHERE ds.sucursal_id<>a.sucursal_id OR ds.sucursal_id<>vs.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.comprobantes c JOIN dbo.series cs ON cs.id=c.serie_id JOIN dbo.ventas v ON v.id=c.venta_id JOIN dbo.series vs ON vs.id=v.serie_id WHERE cs.sucursal_id<>vs.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.comprobantes c JOIN dbo.series cs ON cs.id=c.serie_id JOIN dbo.comprobantes f ON f.id=c.comprobante_referencia_id JOIN dbo.series fs ON fs.id=f.serie_id WHERE cs.sucursal_id<>fs.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.comprobantes c JOIN dbo.series cs ON cs.id=c.serie_id JOIN dbo.devoluciones d ON d.id=c.devolucion_id JOIN dbo.series ds ON ds.id=d.serie_id WHERE cs.sucursal_id<>ds.sucursal_id)
    OR EXISTS (SELECT 1 FROM dbo.almacenes a JOIN dbo.usuarios u ON u.id=a.responsable_id WHERE a.sucursal_id<>u.sucursal_id) THEN
        RAISE EXCEPTION 'Migracion detenida: hay relaciones historicas entre sucursales. Se requiere una reconciliacion explicita.';
    END IF;
END $$;
CREATE TABLE dbo.productos_sucursales (
    id UUID PRIMARY KEY,
    producto_id UUID NOT NULL REFERENCES dbo.productos(id),
    sucursal_id UUID NOT NULL REFERENCES dbo.sucursales(id),
    stock_reservado NUMERIC(18,3) NOT NULL DEFAULT 0 CHECK (stock_reservado >= 0),
    stock_minimo NUMERIC(18,3) NOT NULL DEFAULT 0 CHECK (stock_minimo >= 0),
    UNIQUE (producto_id, sucursal_id)
);
-- Existing minimum is the initial default for each existing branch.
INSERT INTO dbo.productos_sucursales(id,producto_id,sucursal_id,stock_reservado,stock_minimo)
SELECT gen_random_uuid(),p.id,s.id,0,p.stock_minimo FROM dbo.productos p CROSS JOIN dbo.sucursales s;
-- Exact same balance definition as SaldoVentaService (only cancellation NC releases reserve).
CREATE TEMP TABLE saldos_reserva_migracion ON COMMIT DROP AS
SELECT dv.producto_id, s.sucursal_id, dv.id AS detalle_venta_id,
       dv.cantidad
       - COALESCE((SELECT SUM(gd.cantidad) FROM dbo.detalles_guia_remision gd
                  JOIN dbo.guias_remision g ON g.id=gd.guia_remision_id
                  WHERE gd.detalle_venta_id=dv.id AND g.venta_id IS NOT NULL),0)
       - COALESCE((SELECT SUM(nd.cantidad) FROM dbo.detalles_comprobante nd
                  JOIN dbo.detalles_comprobante fd ON fd.id=nd.detalle_referencia_id
                  JOIN dbo.comprobantes nc ON nc.id=nd.comprobante_id
                  JOIN dbo.series ns ON ns.id=nc.serie_id
                  WHERE fd.detalle_venta_id=dv.id AND ns.tipo_documento='NOTA_CREDITO'
                  AND nc.motivo IN ('ANULACION_OPERACION','CANCELACION_PARCIAL')),0) AS pendiente
FROM dbo.detalles_ventas dv JOIN dbo.ventas v ON v.id=dv.venta_id JOIN dbo.series s ON s.id=v.serie_id;
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM saldos_reserva_migracion WHERE pendiente < 0)
       OR EXISTS (SELECT 1 FROM dbo.productos p WHERE p.stock_reservado <> COALESCE(
          (SELECT SUM(r.pendiente) FROM saldos_reserva_migracion r WHERE r.producto_id=p.id),0)) THEN
        RAISE EXCEPTION 'Migracion detenida: las reservas globales no coinciden con los saldos documentales. Reconciliar antes de migrar.';
    END IF;
END $$;
UPDATE dbo.productos_sucursales ps SET stock_reservado=r.pendiente
FROM (SELECT producto_id,sucursal_id,SUM(pendiente) AS pendiente FROM saldos_reserva_migracion GROUP BY producto_id,sucursal_id) r
WHERE ps.producto_id=r.producto_id AND ps.sucursal_id=r.sucursal_id;
-- Refuse to start if any branch was previously selling another branch's stock.
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM dbo.productos_sucursales ps WHERE ps.stock_reservado > COALESCE(
        (SELECT SUM(pa.stock_fisico-pa.stock_revision) FROM dbo.productos_almacenes pa JOIN dbo.almacenes a ON a.id=pa.almacen_id
         WHERE pa.producto_id=ps.producto_id AND a.sucursal_id=ps.sucursal_id AND a.estado),0)) THEN
        RAISE EXCEPTION 'Migracion detenida: una sucursal tiene reservas superiores a su stock utilizable. Reconciliar operaciones.';
    END IF;
END $$;
ALTER TABLE dbo.productos DROP COLUMN stock_reservado, DROP COLUMN stock_minimo;
ALTER TABLE dbo.auditorias_eventos ADD COLUMN sucursal_id UUID REFERENCES dbo.sucursales(id);
-- Historical events cannot be reliably assigned if users have changed branches.
-- Leave them unassigned rather than expose them in a wrong branch.
CREATE INDEX idx_auditoria_sucursal_fecha ON dbo.auditorias_eventos(sucursal_id,fecha DESC);
CREATE INDEX idx_producto_sucursal_sucursal ON dbo.productos_sucursales(sucursal_id);
ALTER TABLE dbo.notificaciones ADD COLUMN sucursal_id UUID REFERENCES dbo.sucursales(id);
CREATE INDEX idx_notificaciones_sucursal ON dbo.notificaciones(sucursal_id);
