package com.ferrered.capa.datos.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Todo lo que muestra la pantalla de reportes: detalle, totales y productos más vendidos.
 * No es una tabla: transporta datos entre capas. Responsable: Módulo C.
 */
public class ResultadoReporte {

    private FiltroReporte filtro;
    private List<FilaReporte> filas = new ArrayList<>();
    private ResumenReporte resumen;
    private List<ProductoVendido> masVendidos = new ArrayList<>();

    public FiltroReporte getFiltro() {
        return filtro;
    }

    public void setFiltro(FiltroReporte filtro) {
        this.filtro = filtro;
    }

    public List<FilaReporte> getFilas() {
        return filas;
    }

    public void setFilas(List<FilaReporte> filas) {
        this.filas = filas;
    }

    public ResumenReporte getResumen() {
        return resumen;
    }

    public void setResumen(ResumenReporte resumen) {
        this.resumen = resumen;
    }

    public List<ProductoVendido> getMasVendidos() {
        return masVendidos;
    }

    public void setMasVendidos(List<ProductoVendido> masVendidos) {
        this.masVendidos = masVendidos;
    }
}
