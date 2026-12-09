package com.ferrered.capa.datos.dto;

import java.math.BigDecimal;

/**
 * Totales del reporte de ventas. devoluciones es null cuando no se puede calcular (filtro por categoría).
 * No es una tabla: transporta datos entre capas. Responsable: Módulo C.
 */
public class ResumenReporte {

    private int cantidadVentas;
    private int unidades;
    private BigDecimal totalVendido;
    private BigDecimal devoluciones;
    private BigDecimal totalNeto;
    private BigDecimal opGravada;
    private BigDecimal igv;
    private BigDecimal gananciaEstimada;

    public ResumenReporte() {
    }

    public int getCantidadVentas() {
        return cantidadVentas;
    }

    public void setCantidadVentas(int cantidadVentas) {
        this.cantidadVentas = cantidadVentas;
    }

    public int getUnidades() {
        return unidades;
    }

    public void setUnidades(int unidades) {
        this.unidades = unidades;
    }

    public BigDecimal getTotalVendido() {
        return totalVendido;
    }

    public void setTotalVendido(BigDecimal totalVendido) {
        this.totalVendido = totalVendido;
    }

    public BigDecimal getDevoluciones() {
        return devoluciones;
    }

    public void setDevoluciones(BigDecimal devoluciones) {
        this.devoluciones = devoluciones;
    }

    public BigDecimal getTotalNeto() {
        return totalNeto;
    }

    public void setTotalNeto(BigDecimal totalNeto) {
        this.totalNeto = totalNeto;
    }

    public BigDecimal getOpGravada() {
        return opGravada;
    }

    public void setOpGravada(BigDecimal opGravada) {
        this.opGravada = opGravada;
    }

    public BigDecimal getIgv() {
        return igv;
    }

    public void setIgv(BigDecimal igv) {
        this.igv = igv;
    }

    public BigDecimal getGananciaEstimada() {
        return gananciaEstimada;
    }

    public void setGananciaEstimada(BigDecimal gananciaEstimada) {
        this.gananciaEstimada = gananciaEstimada;
    }

}
