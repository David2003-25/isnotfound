ALTER TABLE dbo.productos
ADD COLUMN tipo_afectacion_igv VARCHAR(15);

UPDATE dbo.productos
SET tipo_afectacion_igv = 'GRAVADO';

ALTER TABLE dbo.productos
ALTER COLUMN tipo_afectacion_igv SET NOT NULL;

ALTER TABLE dbo.productos
ADD CONSTRAINT CK_productos_afectacion_igv
CHECK (
    tipo_afectacion_igv IN (
        'GRAVADO',
        'EXONERADO',
        'INAFECTO'
    )
);