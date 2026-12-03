ALTER TABLE dbo.productos
    ALTER COLUMN precio_unitario_venta TYPE NUMERIC(18, 4);

ALTER TABLE dbo.sesiones
    ALTER COLUMN fecha_inicio TYPE TIMESTAMPTZ USING fecha_inicio AT TIME ZONE 'America/Lima',
    ALTER COLUMN fecha_vencimiento TYPE TIMESTAMPTZ USING fecha_vencimiento AT TIME ZONE 'America/Lima';
