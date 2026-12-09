package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.InventarioDAO;
import com.ferrered.capa.datos.entidades.Inventario;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

/**
 * Implementación JDBC de InventarioDAO. Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * buscarPorProducto() y ajustarStock() los adelantó el Módulo B porque Ventas los necesita.
 * Los demás métodos siguen pendientes para el Módulo C.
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

    // ----- Pendientes del Módulo C -----

    @Override
    public boolean actualizarStockMinimo(int idProducto, int stockMinimo) throws Exception {
        throw new UnsupportedOperationException("TODO Módulo C - Compras, Inventario y Reportes");
    }

    @Override
    public List<Object[]> listarAlertasStock(String filtroNombre, Integer idCategoria) throws Exception {
        throw new UnsupportedOperationException("TODO Módulo C - Compras, Inventario y Reportes");
    }
}
