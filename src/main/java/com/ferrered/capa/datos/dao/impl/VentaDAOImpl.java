package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.InventarioDAO;
import com.ferrered.capa.datos.dao.VentaDAO;
import com.ferrered.capa.datos.entidades.Comprobante;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.MetodoPago;
import com.ferrered.capa.datos.entidades.Venta;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de VentaDAO. Responsable: Módulo B - Ventas y Devoluciones.
 */
public class VentaDAOImpl implements VentaDAO {

    private final InventarioDAO inventarioDAO;

    public VentaDAOImpl() {
        this(new InventarioDAOImpl());
    }

    public VentaDAOImpl(InventarioDAO inventarioDAO) {
        this.inventarioDAO = inventarioDAO;
    }

    // ------------------------------------------------------------------ CUS-04

    /**
     * Registra la venta completa en UNA transacción:
     *  1. cabecera de la venta
     *  2. cada detalle + descuento de stock (InventarioDAO.ajustarStock con cantidad negativa)
     *  3. comprobante con el siguiente número correlativo de su serie
     * Si algo falla (por ejemplo, stock insuficiente), se hace rollback y no se guarda nada.
     */
    @Override
    public int registrarVenta(Venta v, Comprobante c) throws Exception {
        String sqlVenta = "INSERT INTO venta (subtotal, impuesto, total, estado, id_cliente, id_usuario, "
                + "id_metodo_pago) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id_venta, fecha";
        String sqlDetalle = "INSERT INTO detalle_venta (cantidad, precio_unitario, subtotal, id_venta, "
                + "id_producto) VALUES (?, ?, ?, ?, ?) RETURNING id_detalle_venta";
        String sqlComp = "INSERT INTO comprobante (tipo, serie, numero, subtotal, impuesto, total, estado, "
                + "id_venta) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id_comprobante, fecha_emision";

        try (Connection cn = Conexion.getConexion()) {
            cn.setAutoCommit(false);
            try (PreparedStatement pv = cn.prepareStatement(sqlVenta);
                 PreparedStatement pd = cn.prepareStatement(sqlDetalle);
                 PreparedStatement pc = cn.prepareStatement(sqlComp)) {

                // 1. Cabecera
                pv.setBigDecimal(1, v.getSubtotal());
                pv.setBigDecimal(2, v.getImpuesto());
                pv.setBigDecimal(3, v.getTotal());
                pv.setString(4, v.getEstado());
                pv.setInt(5, v.getIdCliente());
                pv.setInt(6, v.getIdUsuario());
                pv.setInt(7, v.getIdMetodoPago());
                int idVenta;
                try (ResultSet rs = pv.executeQuery()) {
                    rs.next();
                    idVenta = rs.getInt("id_venta");
                    v.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                }

                // 2. Detalles + stock
                for (DetalleVenta d : v.getDetalles()) {
                    pd.setInt(1, d.getCantidad());
                    pd.setBigDecimal(2, d.getPrecioUnitario());
                    pd.setBigDecimal(3, d.getSubtotal());
                    pd.setInt(4, idVenta);
                    pd.setInt(5, d.getIdProducto());
                    try (ResultSet rs = pd.executeQuery()) {
                        rs.next();
                        d.setIdDetalleVenta(rs.getInt(1));
                    }
                    d.setIdVenta(idVenta);
                    inventarioDAO.ajustarStock(cn, d.getIdProducto(), -d.getCantidad());
                }

                // 3. Comprobante (el número se calcula dentro de la transacción)
                String numero = siguienteNumero(cn, c.getSerie());
                pc.setString(1, c.getTipo());
                pc.setString(2, c.getSerie());
                pc.setString(3, numero);
                pc.setBigDecimal(4, v.getSubtotal());
                pc.setBigDecimal(5, v.getImpuesto());
                pc.setBigDecimal(6, v.getTotal());
                pc.setString(7, c.getEstado());
                pc.setInt(8, idVenta);
                try (ResultSet rs = pc.executeQuery()) {
                    rs.next();
                    c.setIdComprobante(rs.getInt("id_comprobante"));
                    c.setFechaEmision(rs.getTimestamp("fecha_emision").toLocalDateTime());
                }

                cn.commit();
                v.setIdVenta(idVenta);
                c.setIdVenta(idVenta);
                c.setNumero(numero);
                c.setSubtotal(v.getSubtotal());
                c.setImpuesto(v.getImpuesto());
                c.setTotal(v.getTotal());
                return idVenta;
            } catch (Exception e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /** Número que tendría el próximo comprobante de la serie (para mostrarlo en pantalla). */
    @Override
    public String siguienteNumeroComprobante(String serie) throws Exception {
        try (Connection cn = Conexion.getConexion()) {
            return siguienteNumero(cn, serie);
        }
    }

    /** Correlativo de 8 dígitos por serie: 00000001, 00000002, ... */
    private String siguienteNumero(Connection cn, String serie) throws Exception {
        String sql = "SELECT COALESCE(MAX(CAST(numero AS INTEGER)), 0) + 1 FROM comprobante WHERE serie = ?";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, serie);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return String.format("%08d", rs.getInt(1));
            }
        }
    }

    @Override
    public List<MetodoPago> listarMetodosPago() throws Exception {
        List<MetodoPago> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT * FROM metodo_pago WHERE estado = TRUE ORDER BY id_metodo_pago");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                MetodoPago m = new MetodoPago();
                m.setIdMetodoPago(rs.getInt("id_metodo_pago"));
                m.setNombre(rs.getString("nombre"));
                m.setDescripcion(rs.getString("descripcion"));
                m.setEstado(rs.getBoolean("estado"));
                lista.add(m);
            }
        }
        return lista;
    }

    // ------------------------------------------------------------------ consultas (usadas en CUS-07)

    /** Venta con sus detalles (incluye código y nombre de cada producto). */
    @Override
    public Venta buscarPorId(int idVenta) throws Exception {
        try (Connection cn = Conexion.getConexion()) {
            Venta v;
            try (PreparedStatement ps = cn.prepareStatement("SELECT * FROM venta WHERE id_venta = ?")) {
                ps.setInt(1, idVenta);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    v = new Venta();
                    v.setIdVenta(rs.getInt("id_venta"));
                    v.setFecha(rs.getTimestamp("fecha").toLocalDateTime());
                    v.setSubtotal(rs.getBigDecimal("subtotal"));
                    v.setImpuesto(rs.getBigDecimal("impuesto"));
                    v.setTotal(rs.getBigDecimal("total"));
                    v.setEstado(rs.getString("estado"));
                    v.setIdCliente(rs.getInt("id_cliente"));
                    v.setIdUsuario(rs.getInt("id_usuario"));
                    v.setIdMetodoPago(rs.getInt("id_metodo_pago"));
                }
            }
            String sqlDet = "SELECT d.*, p.codigo_barras, p.nombre FROM detalle_venta d "
                    + "JOIN producto p ON p.id_producto = d.id_producto WHERE d.id_venta = ? "
                    + "ORDER BY d.id_detalle_venta";
            try (PreparedStatement ps = cn.prepareStatement(sqlDet)) {
                ps.setInt(1, idVenta);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        DetalleVenta d = new DetalleVenta();
                        d.setIdDetalleVenta(rs.getInt("id_detalle_venta"));
                        d.setCantidad(rs.getInt("cantidad"));
                        d.setPrecioUnitario(rs.getBigDecimal("precio_unitario"));
                        d.setSubtotal(rs.getBigDecimal("subtotal"));
                        d.setIdVenta(idVenta);
                        d.setIdProducto(rs.getInt("id_producto"));
                        d.setCodigoBarras(rs.getString("codigo_barras"));
                        d.setNombreProducto(rs.getString("nombre"));
                        v.getDetalles().add(d);
                    }
                }
            }
            return v;
        }
    }

    @Override
    public Venta buscarPorComprobante(String serie, String numero) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT id_venta FROM comprobante WHERE serie = ? AND numero = ?")) {
            ps.setString(1, serie);
            ps.setString(2, numero);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return buscarPorId(rs.getInt(1));
            }
        }
    }

    @Override
    public boolean cambiarEstado(int idVenta, String estado) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement("UPDATE venta SET estado = ? WHERE id_venta = ?")) {
            ps.setString(1, estado);
            ps.setInt(2, idVenta);
            return ps.executeUpdate() > 0;
        }
    }
}
