-- Impide escrituras entre la validación de los datos históricos y los DROP.
LOCK TABLE dbo.pedidos, dbo.compras, dbo.proformas, dbo.ventas, dbo.comprobantes
    IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    -- Toda tasa distinta de cero es histórica, incluso si la base o el IGV son cero.
    IF EXISTS (SELECT 1 FROM dbo.pedidos WHERE tasa_impuesto <> 0 OR igv <> 0 OR otros_cargos <> 0) THEN
        RAISE EXCEPTION 'V6: dbo.pedidos contiene tasas, IGV u otros cargos históricos; revise los datos antes de migrar';
    END IF;
    IF EXISTS (SELECT 1 FROM dbo.compras WHERE tasa_impuesto <> 0 OR igv <> 0 OR otros_cargos <> 0) THEN
        RAISE EXCEPTION 'V6: dbo.compras contiene tasas, IGV u otros cargos históricos; revise los datos antes de migrar';
    END IF;
    IF EXISTS (SELECT 1 FROM dbo.proformas WHERE otros_cargos <> 0) THEN
        RAISE EXCEPTION 'V6: dbo.proformas contiene otros cargos históricos; revise los datos antes de migrar';
    END IF;
    IF EXISTS (SELECT 1 FROM dbo.ventas WHERE otros_cargos <> 0) THEN
        RAISE EXCEPTION 'V6: dbo.ventas contiene otros cargos históricos; revise los datos antes de migrar';
    END IF;
    IF EXISTS (
        SELECT 1 FROM dbo.comprobantes
        WHERE otros_cargos <> 0 OR UPPER(BTRIM(motivo)) = 'CARGOS_ADICIONALES'
    ) THEN
        RAISE EXCEPTION 'V6: dbo.comprobantes contiene otros cargos históricos o notas CARGOS_ADICIONALES; revise los datos antes de migrar';
    END IF;
END
$$;

ALTER TABLE dbo.pedidos
    DROP COLUMN tasa_impuesto,
    DROP COLUMN igv,
    DROP COLUMN otros_cargos;

ALTER TABLE dbo.compras
    DROP COLUMN tasa_impuesto,
    DROP COLUMN igv,
    DROP COLUMN otros_cargos;

ALTER TABLE dbo.proformas DROP COLUMN otros_cargos;
ALTER TABLE dbo.ventas DROP COLUMN otros_cargos;
ALTER TABLE dbo.comprobantes DROP COLUMN otros_cargos;
