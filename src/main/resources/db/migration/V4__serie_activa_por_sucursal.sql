-- No desactivar ni renumerar documentos existentes automáticamente.
DO $$ BEGIN
 IF EXISTS (SELECT 1 FROM dbo.series WHERE estado = true GROUP BY sucursal_id, tipo_documento HAVING count(*) > 1) THEN
  RAISE EXCEPTION 'Existen varias series activas para una sucursal y tipo documental. Resolver antes de migrar.';
 END IF;
END $$;
CREATE UNIQUE INDEX uq_series_activa_sucursal_tipo ON dbo.series(sucursal_id, tipo_documento) WHERE estado = true;
