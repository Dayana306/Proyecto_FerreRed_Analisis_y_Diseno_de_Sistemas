package com.ferrered.capa.datos.dao;

import com.ferrered.capa.datos.dto.FilaReporte;
import com.ferrered.capa.datos.dto.FiltroReporte;
import com.ferrered.capa.datos.dto.ProductoVendido;
import java.math.BigDecimal;
import java.util.List;

/**
 * DAO de reportes (consultas sobre vista_reporte_ventas). Responsable: Módulo C.
 * Todas las consultas EXCLUYEN las ventas anuladas.
 */
public interface ReporteDAO {

    /** CUS-06: líneas vendidas en el rango con los filtros indicados. */
    List<FilaReporte> ventasPorRango(FiltroReporte filtro) throws Exception;

    /**
     * Suma de las devoluciones parciales de las ventas del rango (por fecha de la venta),
     * con los filtros de cajero y método de pago. No aplica el filtro de categoría porque
     * la devolución parcial no guarda qué productos se devolvieron.
     */
    BigDecimal devolucionesParciales(FiltroReporte filtro) throws Exception;

    /** Productos con más unidades vendidas en el rango. */
    List<ProductoVendido> productosMasVendidos(FiltroReporte filtro, int limite) throws Exception;
}
