package com.ferrered.capa.datos.dao;

import com.ferrered.capa.datos.entidades.Proveedor;

/**
 * DAO de Proveedor. Responsable: Módulo C - Compras, Inventario y Reportes.
 * listar() devuelve activos e inactivos (para poder reactivarlos).
 */
public interface ProveedorDAO extends CrudDAO<Proveedor> {

    /** RF-10: para validar que el RUC no esté repetido. */
    Proveedor buscarPorRuc(String ruc) throws Exception;

    /** Activar (true) o desactivar (false) un proveedor. */
    boolean cambiarEstado(int idProveedor, boolean estado) throws Exception;
}
