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
@Table(name = "caja_pagos_motorizados")
public class CourierPayment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "id_motorizado", nullable = false)
    private Integer idMotorizado;

    @Column(name = "fecha_dia", nullable = false)
    private LocalDate fechaDia;

    @Column(name = "total_entregas", nullable = false)
    private int totalEntregas;

    @Column(name = "monto_a_pagar", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoPagar = BigDecimal.ZERO;

    @Column(name = "monto_cobrado", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoCobrado = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal adelantos = BigDecimal.ZERO;

    @Column(name = "saldo_dia", insertable = false, updatable = false, precision = 13, scale = 2)
    private BigDecimal saldoDia;

    @Column(nullable = false)
    private boolean pagado;

    @Column(name = "fecha_pago")
    private LocalDate fechaPago;

    @Lob
    private String observaciones;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    public Long getId() { return id; }
    public Integer getIdMotorizado() { return idMotorizado; }
    public void setIdMotorizado(Integer idMotorizado) { this.idMotorizado = idMotorizado; }
    public LocalDate getFechaDia() { return fechaDia; }
    public void setFechaDia(LocalDate fechaDia) { this.fechaDia = fechaDia; }
    public int getTotalEntregas() { return totalEntregas; }
    public void setTotalEntregas(int totalEntregas) { this.totalEntregas = totalEntregas; }
    public BigDecimal getMontoPagar() { return montoPagar; }
    public void setMontoPagar(BigDecimal montoPagar) { this.montoPagar = montoPagar; }
    public BigDecimal getMontoCobrado() { return montoCobrado; }
    public void setMontoCobrado(BigDecimal montoCobrado) { this.montoCobrado = montoCobrado; }
    public BigDecimal getAdelantos() { return adelantos; }
    public void setAdelantos(BigDecimal adelantos) { this.adelantos = adelantos; }
    public BigDecimal getSaldoDia() { return saldoDia; }
    public boolean isPagado() { return pagado; }
    public void setPagado(boolean pagado) { this.pagado = pagado; }
    public LocalDate getFechaPago() { return fechaPago; }
    public void setFechaPago(LocalDate fechaPago) { this.fechaPago = fechaPago; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
