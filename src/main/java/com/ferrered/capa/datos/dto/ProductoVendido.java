package com.ferrered.capa.datos.dto;

import java.math.BigDecimal;

/**
 * Producto con las unidades e importe vendidos en el rango del reporte.
 * No es una tabla: transporta datos entre capas. Responsable: Módulo C.
 */
public class ProductoVendido {

    private String producto;
    private int cantidad;
    private BigDecimal importe;

    public ProductoVendido() {
    }

    public String getProducto() {
        return producto;
    }

    public void setProducto(String producto) {
        this.producto = producto;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public void setImporte(BigDecimal importe) {
        this.importe = importe;
    }

}
