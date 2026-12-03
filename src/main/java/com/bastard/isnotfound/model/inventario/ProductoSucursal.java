package com.bastard.isnotfound.model.inventario;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Sucursal;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.util.UUID;
@Entity @Getter @Setter @NoArgsConstructor
@Table(name="productos_sucursales", schema="dbo", uniqueConstraints=@UniqueConstraint(columnNames={"producto_id","sucursal_id"}))
public class ProductoSucursal {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="producto_id", nullable=false, updatable=false) private Producto producto;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="sucursal_id", nullable=false, updatable=false) private Sucursal sucursal;
 @Column(name="stock_reservado", nullable=false, precision=18, scale=3) private BigDecimal stockReservado=BigDecimal.ZERO;
 @Column(name="stock_minimo", nullable=false, precision=18, scale=3) private BigDecimal stockMinimo=BigDecimal.ZERO;
}
