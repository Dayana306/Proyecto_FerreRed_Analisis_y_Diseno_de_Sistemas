package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.CompraDAO;
import com.ferrered.capa.datos.dao.InventarioDAO;
import com.ferrered.capa.datos.entidades.Compra;
import com.ferrered.capa.datos.entidades.DetalleCompra;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de CompraDAO. Responsable: Módulo C - Compras, Inventario y Reportes.
 */
public class CompraDAOImpl implements CompraDAO {

    private final InventarioDAO inventarioDAO;

    public CompraDAOImpl() {
        this(new InventarioDAOImpl());
    }

    public CompraDAOImpl(InventarioDAO inventarioDAO) {
        this.inventarioDAO = inventarioDAO;
    }

    /**
     * CUS-05 en UNA transacción:
     *  1. cabecera de la compra
     *  2. cada detalle
     *  3. aumento de stock (InventarioDAO.ajustarStock con cantidad positiva)
     *  4. actualización del precio de compra del producto con el último costo
     * Si algo falla, rollback: el inventario no cambia.
     */
    @Override
    public int registrarCompra(Compra c) throws Exception {
        String sqlCompra = "INSERT INTO compra (subtotal, impuesto, total, estado, id_proveedor, id_usuario) "
                + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id_compra, fecha";
        String sqlDetalle = "INSERT INTO detalle_compra (cantidad, precio_unitario, subtotal, id_compra, "
                + "id_producto) VALUES (?, ?, ?, ?, ?) RETURNING id_detalle_compra";
        String sqlCosto = "UPDATE producto SET precio_compra = ? WHERE id_producto = ?";

        try (Connection cn = Conexion.getConexion()) {
            cn.setAutoCommit(false);
            try (PreparedStatement pc = cn.prepareStatement(sqlCompra);
                 PreparedStatement pd = cn.prepareStatement(sqlDetalle);
                 PreparedStatement pp = cn.prepareStatement(sqlCosto)) {

                pc.setBigDecimal(1, c.getSubtotal());
                pc.setBigDecimal(2, c.getImpuesto());
                pc.setBigDecimal(3, c.getTotal());
                pc.setString(4, c.getEstado());
                pc.setInt(5, c.getIdProveedor());
                pc.setInt(6, c.getIdUsuario());
                int idCompra;
                try (ResultSet rs = pc.executeQuery()) {
                    rs.next();
                    idCompra = rs.getInt("id_compra");
                    c.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                }

                for (DetalleCompra d : c.getDetalles()) {
                    pd.setInt(1, d.getCantidad());
                    pd.setBigDecimal(2, d.getPrecioUnitario());
                    pd.setBigDecimal(3, d.getSubtotal());
                    pd.setInt(4, idCompra);
                    pd.setInt(5, d.getIdProducto());
                    try (ResultSet rs = pd.executeQuery()) {
                        rs.next();
                        d.setIdDetalleCompra(rs.getInt(1));
                    }
                    d.setIdCompra(idCompra);

                    inventarioDAO.ajustarStock(cn, d.getIdProducto(), d.getCantidad());

                    pp.setBigDecimal(1, d.getPrecioUnitario());
                    pp.setInt(2, d.getIdProducto());
                    pp.executeUpdate();
                }

                cn.commit();
                c.setIdCompra(idCompra);
                return idCompra;
            } catch (Exception e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /** Compras entre dos fechas (inclusive), más recientes primero. Sin detalles. */
    @Override
    public List<Compra> listarPorFechas(LocalDate inicio, LocalDate fin) throws Exception {
        String sql = "SELECT * FROM compra WHERE fecha >= ? AND fecha < ? ORDER BY fecha DESC";
        List<Compra> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(inicio));
            ps.setDate(2, Date.valueOf(fin.plusDays(1)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Compra c = new Compra();
                    c.setIdCompra(rs.getInt("id_compra"));
                    c.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                    c.setSubtotal(rs.getBigDecimal("subtotal"));
                    c.setImpuesto(rs.getBigDecimal("impuesto"));
                    c.setTotal(rs.getBigDecimal("total"));
                    c.setEstado(rs.getString("estado"));
                    c.setIdProveedor(rs.getInt("id_proveedor"));
                    c.setIdUsuario(rs.getInt("id_usuario"));
                    lista.add(c);
                }
            }
        }
        return lista;
    }
}
