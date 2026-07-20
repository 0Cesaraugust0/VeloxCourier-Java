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
@Table(name = "caja_pagos_tiendas")
public class StorePayment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "id_tienda", nullable = false)
    private Integer idTienda;

    @Column(name = "fecha_ciclo", nullable = false)
    private LocalDate fechaCiclo;

    @Column(name = "monto_cobrar", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoCobrar = BigDecimal.ZERO;

    @Column(name = "monto_devolver", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoDevolver = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean pagado;

    @Column(name = "fecha_pago")
    private LocalDate fechaPago;

    @Lob
    private String observaciones;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    public Long getId() { return id; }
    public Integer getIdTienda() { return idTienda; }
    public void setIdTienda(Integer idTienda) { this.idTienda = idTienda; }
    public LocalDate getFechaCiclo() { return fechaCiclo; }
    public void setFechaCiclo(LocalDate fechaCiclo) { this.fechaCiclo = fechaCiclo; }
    public BigDecimal getMontoCobrar() { return montoCobrar; }
    public void setMontoCobrar(BigDecimal montoCobrar) { this.montoCobrar = montoCobrar; }
    public BigDecimal getMontoDevolver() { return montoDevolver; }
    public void setMontoDevolver(BigDecimal montoDevolver) { this.montoDevolver = montoDevolver; }
    public boolean isPagado() { return pagado; }
    public void setPagado(boolean pagado) { this.pagado = pagado; }
    public LocalDate getFechaPago() { return fechaPago; }
    public void setFechaPago(LocalDate fechaPago) { this.fechaPago = fechaPago; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
