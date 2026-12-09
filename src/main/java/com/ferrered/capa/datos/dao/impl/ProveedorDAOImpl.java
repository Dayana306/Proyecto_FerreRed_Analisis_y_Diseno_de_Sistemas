package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.ProveedorDAO;
import com.ferrered.capa.datos.entidades.Proveedor;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de ProveedorDAO. Responsable: Módulo C - Compras, Inventario y Reportes.
 */
public class ProveedorDAOImpl implements ProveedorDAO {

    @Override
    public Proveedor buscarPorRuc(String ruc) throws Exception {
        return buscarUno("SELECT * FROM proveedor WHERE ruc = ?", ruc);
    }

    @Override
    public Proveedor buscarPorId(int id) throws Exception {
        return buscarUno("SELECT * FROM proveedor WHERE id_proveedor = ?", id);
    }

    /** Activos primero, luego inactivos; ordenados por razón social. */
    @Override
    public List<Proveedor> listar() throws Exception {
        List<Proveedor> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT * FROM proveedor ORDER BY estado DESC, razon_social");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(rs));
            }
        }
        return lista;
    }

    @Override
    public int insertar(Proveedor p) throws Exception {
        String sql = "INSERT INTO proveedor (ruc, razon_social, telefono, direccion, email) "
                + "VALUES (?, ?, ?, ?, ?) RETURNING id_proveedor";
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            llenar(ps, p);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                p.setIdProveedor(id);
                p.setEstado(true);
                return id;
            }
        }
    }

    @Override
    public boolean actualizar(Proveedor p) throws Exception {
        String sql = "UPDATE proveedor SET ruc = ?, razon_social = ?, telefono = ?, direccion = ?, email = ? "
                + "WHERE id_proveedor = ?";
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            llenar(ps, p);
            ps.setInt(6, p.getIdProveedor());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean cambiarEstado(int idProveedor, boolean estado) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement("UPDATE proveedor SET estado = ? WHERE id_proveedor = ?")) {
            ps.setBoolean(1, estado);
            ps.setInt(2, idProveedor);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean desactivar(int id) throws Exception {
        return cambiarEstado(id, false);
    }

    // ------------------------------------------------------------------ auxiliares

    private void llenar(PreparedStatement ps, Proveedor p) throws SQLException {
        ps.setString(1, p.getRuc());
        ps.setString(2, p.getRazonSocial());
        ps.setString(3, p.getTelefono());
        ps.setString(4, p.getDireccion());
        ps.setString(5, p.getEmail());
    }

    private Proveedor buscarUno(String sql, Object valor) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, valor);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    private Proveedor mapear(ResultSet rs) throws SQLException {
        Proveedor p = new Proveedor();
        p.setIdProveedor(rs.getInt("id_proveedor"));
        p.setRuc(rs.getString("ruc"));
        p.setRazonSocial(rs.getString("razon_social"));
        p.setTelefono(rs.getString("telefono"));
        p.setDireccion(rs.getString("direccion"));
        p.setEmail(rs.getString("email"));
        p.setEstado(rs.getBoolean("estado"));
        return p;
    }
}
