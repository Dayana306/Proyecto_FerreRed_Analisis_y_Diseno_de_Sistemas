package com.ferrered.capa.datos.dao.impl;

import com.ferrered.capa.datos.conexion.Conexion;
import com.ferrered.capa.datos.dao.ClienteDAO;
import com.ferrered.capa.datos.entidades.Cliente;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación JDBC de ClienteDAO. Responsable: Módulo B - Ventas y Devoluciones.
 */
public class ClienteDAOImpl implements ClienteDAO {

    @Override
    public Cliente buscarPorDocumento(String dniRuc) throws Exception {
        return buscarUno("SELECT * FROM cliente WHERE dni_ruc = ?", dniRuc.trim());
    }

    /** "Cliente Varios" es el cliente sin documento creado en 02_datos_prueba.sql. */
    @Override
    public Cliente buscarClienteVarios() throws Exception {
        return buscarUno("SELECT * FROM cliente WHERE dni_ruc IS NULL AND nombres = ? "
                + "ORDER BY id_cliente LIMIT 1", "Cliente");
    }

    @Override
    public Cliente buscarPorId(int id) throws Exception {
        return buscarUno("SELECT * FROM cliente WHERE id_cliente = ?", id);
    }

    @Override
    public List<Cliente> listar() throws Exception {
        List<Cliente> lista = new ArrayList<>();
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT * FROM cliente WHERE estado = TRUE ORDER BY nombres, apellidos");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(rs));
            }
        }
        return lista;
    }

    @Override
    public int insertar(Cliente c) throws Exception {
        String sql = "INSERT INTO cliente (nombres, apellidos, dni_ruc, telefono, direccion, email) "
                + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id_cliente";
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, c.getNombres());
            ps.setString(2, c.getApellidos());
            ps.setString(3, c.getDniRuc());
            ps.setString(4, c.getTelefono());
            ps.setString(5, c.getDireccion());
            ps.setString(6, c.getEmail());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                c.setIdCliente(id);
                c.setEstado(true);
                return id;
            }
        }
    }

    @Override
    public boolean actualizar(Cliente c) throws Exception {
        String sql = "UPDATE cliente SET nombres = ?, apellidos = ?, dni_ruc = ?, telefono = ?, "
                + "direccion = ?, email = ? WHERE id_cliente = ?";
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, c.getNombres());
            ps.setString(2, c.getApellidos());
            ps.setString(3, c.getDniRuc());
            ps.setString(4, c.getTelefono());
            ps.setString(5, c.getDireccion());
            ps.setString(6, c.getEmail());
            ps.setInt(7, c.getIdCliente());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean desactivar(int id) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement("UPDATE cliente SET estado = FALSE WHERE id_cliente = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // ------------------------------------------------------------------ auxiliares

    private Cliente buscarUno(String sql, Object valor) throws Exception {
        try (Connection cn = Conexion.getConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, valor);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    private Cliente mapear(ResultSet rs) throws SQLException {
        Cliente c = new Cliente();
        c.setIdCliente(rs.getInt("id_cliente"));
        c.setNombres(rs.getString("nombres"));
        c.setApellidos(rs.getString("apellidos"));
        c.setDniRuc(rs.getString("dni_ruc"));
        c.setTelefono(rs.getString("telefono"));
        c.setDireccion(rs.getString("direccion"));
        c.setEmail(rs.getString("email"));
        c.setEstado(rs.getBoolean("estado"));
        return c;
    }
}
