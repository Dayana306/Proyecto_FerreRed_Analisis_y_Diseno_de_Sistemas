package com.ferrered.capa.datos.entidades;

import java.math.BigDecimal;

/**
 * Entidad DetalleCompra (tabla detalle_compra).
 * Capa de datos - Modelo (MVC).
 */
public class DetalleCompra {

    private int idDetalleCompra;
    private int cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal subtotal;
    private int idCompra;
    private int idProducto;

    // ---- Campos de apoyo (NO son columnas de detalle_compra) ----
    // Se usan para mostrar el detalle en pantalla y avisar si el costo supera el precio de venta.
    private String codigoBarras;
    private String nombreProducto;
    private BigDecimal precioVentaActual;

    public DetalleCompra() {
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public void setCodigoBarras(String codigoBarras) {
        this.codigoBarras = codigoBarras;
    }

    public String getNombreProducto() {
        return nombreProducto;
    }

    public void setNombreProducto(String nombreProducto) {
        this.nombreProducto = nombreProducto;
    }

    public BigDecimal getPrecioVentaActual() {
        return precioVentaActual;
    }

    public void setPrecioVentaActual(BigDecimal precioVentaActual) {
        this.precioVentaActual = precioVentaActual;
    }

    public int getIdDetalleCompra() {
        return idDetalleCompra;
    }

    public void setIdDetalleCompra(int idDetalleCompra) {
        this.idDetalleCompra = idDetalleCompra;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getPrecioUnitario() {
        return precioUnitario;
    }

    public void setPrecioUnitario(BigDecimal precioUnitario) {
        this.precioUnitario = precioUnitario;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }

    public int getIdCompra() {
        return idCompra;
    }

    public void setIdCompra(int idCompra) {
        this.idCompra = idCompra;
    }

    public int getIdProducto() {
        return idProducto;
    }

    public void setIdProducto(int idProducto) {
        this.idProducto = idProducto;
    }

}
