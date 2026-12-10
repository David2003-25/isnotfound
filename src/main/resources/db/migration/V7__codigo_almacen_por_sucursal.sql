CREATE UNIQUE INDEX IF NOT EXISTS uq_almacenes_sucursal_codigo
    ON dbo.almacenes (sucursal_id, codigo);

ALTER TABLE dbo.almacenes DROP CONSTRAINT IF EXISTS almacenes_codigo_key;
