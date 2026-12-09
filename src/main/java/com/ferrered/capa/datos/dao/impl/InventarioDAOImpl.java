package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.InventarioDAO;
import com.ferrered.capa.datos.entidades.Inventario;
import com.ferrered.capa.datos.entidades.Producto;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de InventarioDAO. Responsable: Módulo C - Compras, Inventario y Reportes.
 */
public class InventarioDAOImpl implements InventarioDAO {

    @Override
    public Inventario buscarPorProducto(int idProducto) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement("SELECT * FROM inventario WHERE id_producto = ?")) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Inventario i = new Inventario();
                i.setIdInventario(rs.getInt("id_inventario"));
                i.setStockActual(rs.getInt("stock_actual"));
                i.setStockMinimo(rs.getInt("stock_minimo"));
                i.setFechaActualizacion(rs.getTimestamp("fecha_actualizacion").toLocalDateTime());
                i.setIdProducto(rs.getInt("id_producto"));
                return i;
            }
        }
    }

    /**
     * CONTRATO COMPARTIDO (Ventas, Compras, Devoluciones).
     * Suma (cantidad > 0) o resta (cantidad < 0) unidades usando la conexión de quien llama,
     * para que quede dentro de SU transacción. NO hace commit ni cierra la conexión.
     *
     * La condición "stock_actual + ? >= 0" hace que la base de datos nunca deje stock negativo,
     * aunque dos ventas ocurran al mismo tiempo.
     *
     * @throws IllegalStateException si el stock no alcanza o el producto no tiene inventario
     */
    @Override
    public void ajustarStock(Connection cn, int idProducto, int cantidad) throws Exception {
        String sql = "UPDATE inventario SET stock_actual = stock_actual + ?, "
                + "fecha_actualizacion = CURRENT_TIMESTAMP "
                + "WHERE id_producto = ? AND stock_actual + ? >= 0";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, idProducto);
            ps.setInt(3, cantidad);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException(mensajeFallo(cn, idProducto));
            }
        }
    }

    /** Arma un mensaje claro de por qué no se pudo ajustar el stock. */
    private String mensajeFallo(Connection cn, int idProducto) throws Exception {
        String sql = "SELECT p.nombre, i.stock_actual FROM producto p "
                + "LEFT JOIN inventario i ON i.id_producto = p.id_producto WHERE p.id_producto = ?";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "El producto con id " + idProducto + " no existe";
                }
                int stock = rs.getInt("stock_actual");
                if (rs.wasNull()) {
                    return "El producto " + rs.getString("nombre") + " no tiene registro de inventario";
                }
                return "Stock insuficiente para " + rs.getString("nombre") + ". Disponible: " + stock;
            }
        }
    }

    @Override
    public boolean actualizarStockMinimo(int idProducto, int stockMinimo) throws Exception {
        String sql = "UPDATE inventario SET stock_minimo = ?, fecha_actualizacion = CURRENT_TIMESTAMP "
                + "WHERE id_producto = ?";
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setInt(1, stockMinimo);
            ps.setInt(2, idProducto);
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * CUS-03: lee vista_stock_minimo y la une con producto para traer los precios
     * (los necesita "Generar Solicitud de Compra"). Ordena por lo más urgente primero:
     * mayor cantidad faltante respecto al mínimo.
     */
    @Override
    public List<Producto> listarAlertasStock(String filtroNombre, Integer idCategoria) throws Exception {
        StringBuilder sql = new StringBuilder(
                "SELECT v.*, p.precio_compra, p.precio_venta FROM vista_stock_minimo v "
                        + "JOIN producto p ON p.id_producto = v.id_producto WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (filtroNombre != null && !filtroNombre.trim().isEmpty()) {
            sql.append("AND (v.nombre ILIKE ? OR v.codigo_barras ILIKE ?) ");
            String patron = "%" + filtroNombre.trim() + "%";
            params.add(patron);
            params.add(patron);
        }
        if (idCategoria != null && idCategoria > 0) {
            sql.append("AND v.id_categoria = ? ");
            params.add(idCategoria);
        }
        sql.append("ORDER BY (v.stock_minimo - v.stock_actual) DESC, v.nombre");

        List<Producto> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Producto p = new Producto();
                    p.setIdProducto(rs.getInt("id_producto"));
                    p.setCodigoBarras(rs.getString("codigo_barras"));
                    p.setNombre(rs.getString("nombre"));
                    p.setIdCategoria(rs.getInt("id_categoria"));
                    p.setNombreCategoria(rs.getString("categoria"));
                    p.setStockActual(rs.getInt("stock_actual"));
                    p.setStockMinimo(rs.getInt("stock_minimo"));
                    p.setPrecioCompra(rs.getBigDecimal("precio_compra"));
                    p.setPrecioVenta(rs.getBigDecimal("precio_venta"));
                    p.setEstado(true);
                    lista.add(p);
                }
            }
        }
        return lista;
    }
}
