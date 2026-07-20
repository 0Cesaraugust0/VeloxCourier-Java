package pe.velox.courier.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ordenes")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String codigo;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "hora_asignacion", length = 20)
    private String horaAsignacion;

    @Column(name = "id_tienda", nullable = false)
    private Integer idTienda;

    @Column(name = "id_origen", nullable = false)
    private Integer idOrigen;

    @Column(name = "id_distrito", nullable = false)
    private Integer idDistrito;

    @Column(name = "id_motorizado")
    private Integer idMotorizado;

    @Column(name = "dest_nombre", nullable = false, length = 150)
    private String destinatario;

    @Column(name = "dest_telefono", length = 20)
    private String telefono;

    @Column(name = "dest_telefono_2", length = 20)
    private String telefono2;

    @Column(name = "dest_direccion", nullable = false, length = 250)
    private String direccion;

    @Column(nullable = false, length = 20)
    private String estado = "en-proceso";

    @Column(name = "metodo_pago", length = 20)
    private String metodoPago;

    @Column(name = "pago_velox", length = 20)
    private String pagoVelox;

    @Column(name = "delivery_base", nullable = false, precision = 10, scale = 2)
    private BigDecimal deliveryBase = BigDecimal.ZERO;

    @Column(name = "monto_adicional", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoAdicional = BigDecimal.ZERO;

    @Column(name = "delivery_total", insertable = false, updatable = false, precision = 11, scale = 2)
    private BigDecimal deliveryTotal;

    @Column(name = "monto_cobrado", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoCobrado = BigDecimal.ZERO;

    @Column(name = "monto_producto", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoProducto = BigDecimal.ZERO;

    @Column(name = "pago_moto_base", nullable = false, precision = 10, scale = 2)
    private BigDecimal pagoMotoBase = BigDecimal.ZERO;

    @Column(name = "pago_moto_adicional", nullable = false, precision = 10, scale = 2)
    private BigDecimal pagoMotoAdicional = BigDecimal.ZERO;

    @Column(name = "pago_moto_total", insertable = false, updatable = false, precision = 11, scale = 2)
    private BigDecimal pagoMotoTotal;

    @Column(name = "producto_especial", nullable = false)
    private boolean productoEspecial;

    @Lob
    private String observaciones;

    @Column(name = "reprogramado_de")
    private Long reprogramadoDe;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime actualizadoEn;

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public String getHoraAsignacion() { return horaAsignacion; }
    public void setHoraAsignacion(String horaAsignacion) { this.horaAsignacion = horaAsignacion; }
    public Integer getIdTienda() { return idTienda; }
    public void setIdTienda(Integer idTienda) { this.idTienda = idTienda; }
    public Integer getIdOrigen() { return idOrigen; }
    public void setIdOrigen(Integer idOrigen) { this.idOrigen = idOrigen; }
    public Integer getIdDistrito() { return idDistrito; }
    public void setIdDistrito(Integer idDistrito) { this.idDistrito = idDistrito; }
    public Integer getIdMotorizado() { return idMotorizado; }
    public void setIdMotorizado(Integer idMotorizado) { this.idMotorizado = idMotorizado; }
    public String getDestinatario() { return destinatario; }
    public void setDestinatario(String destinatario) { this.destinatario = destinatario; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getTelefono2() { return telefono2; }
    public void setTelefono2(String telefono2) { this.telefono2 = telefono2; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getMetodoPago() { return metodoPago; }
    public void setMetodoPago(String metodoPago) { this.metodoPago = metodoPago; }
    public String getPagoVelox() { return pagoVelox; }
    public void setPagoVelox(String pagoVelox) { this.pagoVelox = pagoVelox; }
    public BigDecimal getDeliveryBase() { return deliveryBase; }
    public void setDeliveryBase(BigDecimal deliveryBase) { this.deliveryBase = deliveryBase; }
    public BigDecimal getMontoAdicional() { return montoAdicional; }
    public void setMontoAdicional(BigDecimal montoAdicional) { this.montoAdicional = montoAdicional; }
    public BigDecimal getDeliveryTotal() { return deliveryTotal; }
    public BigDecimal getMontoCobrado() { return montoCobrado; }
    public void setMontoCobrado(BigDecimal montoCobrado) { this.montoCobrado = montoCobrado; }
    public BigDecimal getMontoProducto() { return montoProducto; }
    public void setMontoProducto(BigDecimal montoProducto) { this.montoProducto = montoProducto; }
    public BigDecimal getPagoMotoBase() { return pagoMotoBase; }
    public void setPagoMotoBase(BigDecimal pagoMotoBase) { this.pagoMotoBase = pagoMotoBase; }
    public BigDecimal getPagoMotoAdicional() { return pagoMotoAdicional; }
    public void setPagoMotoAdicional(BigDecimal pagoMotoAdicional) { this.pagoMotoAdicional = pagoMotoAdicional; }
    public BigDecimal getPagoMotoTotal() { return pagoMotoTotal; }
    public boolean isProductoEspecial() { return productoEspecial; }
    public void setProductoEspecial(boolean productoEspecial) { this.productoEspecial = productoEspecial; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public Long getReprogramadoDe() { return reprogramadoDe; }
    public void setReprogramadoDe(Long reprogramadoDe) { this.reprogramadoDe = reprogramadoDe; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
}
