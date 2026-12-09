package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.ReporteDAO;
import com.ferrered.capa.datos.dto.FilaReporte;
import com.ferrered.capa.datos.dto.FiltroReporte;
import com.ferrered.capa.datos.dto.ProductoVendido;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de ReporteDAO. Responsable: Módulo C - Compras, Inventario y Reportes.
 */
public class ReporteDAOImpl implements ReporteDAO {

    @Override
    public List<FilaReporte> ventasPorRango(FiltroReporte f) throws Exception {
        StringBuilder sql = new StringBuilder(
                "SELECT r.*, c.serie || '-' || c.numero AS comprobante, cat.nombre AS categoria "
                        + "FROM vista_reporte_ventas r "
                        + "JOIN comprobante c ON c.id_venta = r.id_venta "
                        + "JOIN categoria cat ON cat.id_categoria = r.id_categoria ");
        List<Object> params = new ArrayList<>();
        agregarFiltros(sql, params, f, "r", true);
        sql.append("ORDER BY r.fecha, r.id_venta, r.producto");

        List<FilaReporte> filas = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = preparar(cn, sql.toString(), params);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                FilaReporte fila = new FilaReporte();
                fila.setIdVenta(rs.getInt("id_venta"));
                fila.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                fila.setComprobante(rs.getString("comprobante"));
                fila.setEstado(rs.getString("estado"));
                fila.setCajero(rs.getString("cajero"));
                fila.setMetodoPago(rs.getString("metodo_pago"));
                fila.setProducto(rs.getString("producto"));
                fila.setCategoria(rs.getString("categoria"));
                fila.setCantidad(rs.getInt("cantidad"));
                fila.setPrecioUnitario(rs.getBigDecimal("precio_unitario"));
                fila.setSubtotal(rs.getBigDecimal("subtotal"));
                fila.setGanancia(rs.getBigDecimal("ganancia_estimada"));
                filas.add(fila);
            }
        }
        return filas;
    }

    @Override
    public BigDecimal devolucionesParciales(FiltroReporte f) throws Exception {
        StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(SUM(d.monto), 0) FROM devolucion d "
                        + "JOIN venta v ON v.id_venta = d.id_venta ");
        List<Object> params = new ArrayList<>();
        agregarFiltros(sql, params, f, "v", false);
        sql.append("AND v.estado = 'Devuelta parcial'");
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = preparar(cn, sql.toString(), params);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    @Override
    public List<ProductoVendido> productosMasVendidos(FiltroReporte f, int limite) throws Exception {
        StringBuilder sql = new StringBuilder(
                "SELECT r.producto, SUM(r.cantidad) AS unidades, SUM(r.subtotal) AS importe "
                        + "FROM vista_reporte_ventas r ");
        List<Object> params = new ArrayList<>();
        agregarFiltros(sql, params, f, "r", true);
        sql.append("GROUP BY r.id_producto, r.producto ORDER BY unidades DESC, importe DESC LIMIT ?");
        params.add(limite);

        List<ProductoVendido> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = preparar(cn, sql.toString(), params);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ProductoVendido p = new ProductoVendido();
                p.setProducto(rs.getString("producto"));
                p.setCantidad(rs.getInt("unidades"));
                p.setImporte(rs.getBigDecimal("importe"));
                lista.add(p);
            }
        }
        return lista;
    }

    // ------------------------------------------------------------------ auxiliares

    /**
     * Agrega el WHERE común: rango de fechas (fin inclusive), venta no anulada y filtros opcionales.
     * @param alias      alias de la tabla/vista que tiene fecha, estado, id_usuario, id_metodo_pago
     * @param categoria  si se aplica el filtro de categoría (solo existe en la vista)
     */
    private void agregarFiltros(StringBuilder sql, List<Object> params, FiltroReporte f,
                                String alias, boolean categoria) {
        sql.append("WHERE ").append(alias).append(".fecha >= ? AND ").append(alias).append(".fecha < ? ")
                .append("AND ").append(alias).append(".estado <> 'Anulada' ");
        params.add(Date.valueOf(f.getInicio()));
        params.add(Date.valueOf(f.getFin().plusDays(1)));
        if (f.getIdUsuario() != null && f.getIdUsuario() > 0) {
            sql.append("AND ").append(alias).append(".id_usuario = ? ");
            params.add(f.getIdUsuario());
        }
        if (f.getIdMetodoPago() != null && f.getIdMetodoPago() > 0) {
            sql.append("AND ").append(alias).append(".id_metodo_pago = ? ");
            params.add(f.getIdMetodoPago());
        }
        if (categoria && f.getIdCategoria() != null && f.getIdCategoria() > 0) {
            sql.append("AND ").append(alias).append(".id_categoria = ? ");
            params.add(f.getIdCategoria());
        }
    }

    private PreparedStatement preparar(Connection cn, String sql, List<Object> params) throws Exception {
        PreparedStatement ps = cn.prepareStatement(sql);
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
        return ps;
    }
}
