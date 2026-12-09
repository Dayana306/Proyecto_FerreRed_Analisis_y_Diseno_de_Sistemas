package com.ferrered.capa.datos.dto;

import java.time.LocalDate;

/**
 * Filtros del reporte de ventas (CUS-06). null en un filtro opcional = sin filtrar.
 * No es una tabla: transporta datos entre capas. Responsable: Módulo C.
 */
public class FiltroReporte {

    private LocalDate inicio;
    private LocalDate fin;
    private Integer idUsuario;
    private Integer idMetodoPago;
    private Integer idCategoria;

    public FiltroReporte() {
    }

    public LocalDate getInicio() {
        return inicio;
    }

    public void setInicio(LocalDate inicio) {
        this.inicio = inicio;
    }

    public LocalDate getFin() {
        return fin;
    }

    public void setFin(LocalDate fin) {
        this.fin = fin;
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Integer idUsuario) {
        this.idUsuario = idUsuario;
    }

    public Integer getIdMetodoPago() {
        return idMetodoPago;
    }

    public void setIdMetodoPago(Integer idMetodoPago) {
        this.idMetodoPago = idMetodoPago;
    }

    public Integer getIdCategoria() {
        return idCategoria;
    }

    public void setIdCategoria(Integer idCategoria) {
        this.idCategoria = idCategoria;
    }

}
