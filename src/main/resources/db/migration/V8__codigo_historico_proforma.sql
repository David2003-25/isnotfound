ALTER TABLE dbo.detalles_proforma ADD COLUMN codigo_producto VARCHAR(8);

UPDATE dbo.detalles_proforma AS detalle
SET codigo_producto = producto.codigo_producto
FROM dbo.productos AS producto
WHERE producto.id = detalle.producto_id;
