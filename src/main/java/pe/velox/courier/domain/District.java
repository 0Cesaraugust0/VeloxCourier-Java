package pe.velox.courier.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "distritos")
public class District {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "id_zona", nullable = false)
    private Integer idZona;

    @Column(name = "precio_delivery", nullable = false, precision = 8, scale = 2)
    private BigDecimal precioDelivery = BigDecimal.ZERO;

    @Column(name = "pago_motorizado", nullable = false, precision = 8, scale = 2)
    private BigDecimal pagoMotorizado = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime actualizadoEn;

    public Integer getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Integer getIdZona() { return idZona; }
    public void setIdZona(Integer idZona) { this.idZona = idZona; }
    public BigDecimal getPrecioDelivery() { return precioDelivery; }
    public void setPrecioDelivery(BigDecimal precioDelivery) { this.precioDelivery = precioDelivery; }
    public BigDecimal getPagoMotorizado() { return pagoMotorizado; }
    public void setPagoMotorizado(BigDecimal pagoMotorizado) { this.pagoMotorizado = pagoMotorizado; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
}
