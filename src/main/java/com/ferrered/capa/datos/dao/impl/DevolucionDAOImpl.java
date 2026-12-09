package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.DevolucionDAO;
import com.ferrered.capa.datos.dao.InventarioDAO;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.Devolucion;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de DevolucionDAO. Responsable: Módulo B - Ventas y Devoluciones.
 */
public class DevolucionDAOImpl implements DevolucionDAO {

    public static final String VENTA_ANULADA = "Anulada";
    public static final String VENTA_DEVUELTA_PARCIAL = "Devuelta parcial";
    public static final String VENTA_COMPLETADA = "Completada";

    private final InventarioDAO inventarioDAO;

    public DevolucionDAOImpl() {
        this(new InventarioDAOImpl());
    }

    public DevolucionDAOImpl(InventarioDAO inventarioDAO) {
        this.inventarioDAO = inventarioDAO;
    }

    /**
     * CUS-07 en UNA transacción:
     *  1. Cambia el estado de la venta, SOLO si sigue "Completada" (evita procesar dos veces).
     *  2. Registra la devolución.
     *  3. Reingresa al inventario las unidades devueltas.
     *  4. Si es anulación total, marca el comprobante como "Anulado".
     */
    @Override
    public int registrarDevolucion(Devolucion d, List<DetalleVenta> items, boolean anulacionTotal) throws Exception {
        String sqlVenta = "UPDATE venta SET estado = ? WHERE id_venta = ? AND estado = ?";
        String sqlDev = "INSERT INTO devolucion (motivo, monto, estado, id_venta, id_usuario) "
                + "VALUES (?, ?, ?, ?, ?) RETURNING id_devolucion, fecha";
        String sqlComp = "UPDATE comprobante SET estado = 'Anulado' WHERE id_venta = ?";

        try (Connection cn = Conexion.getConexion()) {
            cn.setAutoCommit(false);
            try (PreparedStatement pv = cn.prepareStatement(sqlVenta);
                 PreparedStatement pd = cn.prepareStatement(sqlDev);
                 PreparedStatement pc = cn.prepareStatement(sqlComp)) {

                // 1. Estado de la venta
                pv.setString(1, anulacionTotal ? VENTA_ANULADA : VENTA_DEVUELTA_PARCIAL);
                pv.setInt(2, d.getIdVenta());
                pv.setString(3, VENTA_COMPLETADA);
                if (pv.executeUpdate() == 0) {
                    throw new IllegalStateException("La venta ya fue anulada o ya tuvo una devolución");
                }

                // 2. Devolución
                pd.setString(1, d.getMotivo());
                pd.setBigDecimal(2, d.getMonto());
                pd.setString(3, d.getEstado());
                pd.setInt(4, d.getIdVenta());
                pd.setInt(5, d.getIdUsuario());
                try (ResultSet rs = pd.executeQuery()) {
                    rs.next();
                    d.setIdDevolucion(rs.getInt("id_devolucion"));
                    d.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                }

                // 3. Reingreso de stock
                for (DetalleVenta item : items) {
                    if (item.getCantidad() > 0) {
                        inventarioDAO.ajustarStock(cn, item.getIdProducto(), item.getCantidad());
                    }
                }

                // 4. Comprobante
                if (anulacionTotal) {
                    pc.setInt(1, d.getIdVenta());
                    pc.executeUpdate();
                }

                cn.commit();
                return d.getIdDevolucion();
            } catch (Exception e) {
                cn.rollback();
                throw e;
            }
        }
    }

    @Override
    public List<Devolucion> listarPorVenta(int idVenta) throws Exception {
        List<Devolucion> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT * FROM devolucion WHERE id_venta = ? ORDER BY fecha")) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Devolucion d = new Devolucion();
                    d.setIdDevolucion(rs.getInt("id_devolucion"));
                    d.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                    d.setMotivo(rs.getString("motivo"));
                    d.setMonto(rs.getBigDecimal("monto"));
                    d.setEstado(rs.getString("estado"));
                    d.setIdVenta(rs.getInt("id_venta"));
                    d.setIdUsuario(rs.getInt("id_usuario"));
                    lista.add(d);
                }
            }
        }
        return lista;
    }
}
