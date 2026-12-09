package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.ProveedorDAO;
import com.ferrered.capa.datos.dao.impl.ProveedorDAOImpl;
import com.ferrered.capa.datos.entidades.Proveedor;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Validador;
import java.util.ArrayList;
import java.util.List;

/**
 * RF-10 Gestionar proveedores. Responsable: Módulo C - Compras, Inventario y Reportes.
 */
public class ProveedorController {

    private final ProveedorDAO proveedorDAO;

    public ProveedorController() {
        this(new ProveedorDAOImpl());
    }

    /** Constructor para pruebas unitarias. */
    public ProveedorController(ProveedorDAO proveedorDAO) {
        this.proveedorDAO = proveedorDAO;
    }

    // ================================================================== consultas

    /** Todos los proveedores (activos e inactivos). */
    public List<Proveedor> listar() throws Exception {
        return proveedorDAO.listar();
    }

    /** Solo activos: para el combo de la pantalla de compras. */
    public List<Proveedor> listarActivos() throws Exception {
        List<Proveedor> activos = new ArrayList<>();
        for (Proveedor p : proveedorDAO.listar()) {
            if (p.isEstado()) {
                activos.add(p);
            }
        }
        return activos;
    }

    /** Filtra en memoria por RUC o razón social. */
    public List<Proveedor> filtrar(List<Proveedor> lista, String texto) {
        if (Validador.vacio(texto)) {
            return lista;
        }
        String t = texto.trim().toLowerCase();
        List<Proveedor> resultado = new ArrayList<>();
        for (Proveedor p : lista) {
            if (p.getRuc().contains(t) || p.getRazonSocial().toLowerCase().contains(t)) {
                resultado.add(p);
            }
        }
        return resultado;
    }

    // ================================================================== operaciones

    public int registrar(Proveedor p) throws Exception {
        normalizar(p);
        validar(p);
        verificarRucUnico(p.getRuc(), 0);
        return proveedorDAO.insertar(p);
    }

    public boolean modificar(Proveedor p) throws Exception {
        if (p.getIdProveedor() <= 0) {
            throw new NegocioException("Seleccione un proveedor de la lista para modificar");
        }
        normalizar(p);
        validar(p);
        verificarRucUnico(p.getRuc(), p.getIdProveedor());
        return proveedorDAO.actualizar(p);
    }

    /** Un proveedor desactivado ya no aparece al registrar compras, pero conserva su historial. */
    public boolean cambiarEstado(int idProveedor, boolean activar) throws Exception {
        if (idProveedor <= 0) {
            throw new NegocioException("Seleccione un proveedor de la lista");
        }
        return proveedorDAO.cambiarEstado(idProveedor, activar);
    }

    // ================================================================== reglas

    /** Package-private para probarlo con JUnit sin base de datos. */
    void validar(Proveedor p) throws NegocioException {
        // RUC peruano: 11 dígitos que empiezan con 10 (persona natural) o 15, 17, 20 (empresas y otros)
        if (p.getRuc() == null || !p.getRuc().matches("(10|15|17|20)\\d{9}")) {
            throw new NegocioException("El RUC debe tener 11 dígitos y empezar con 10, 15, 17 o 20");
        }
        if (Validador.vacio(p.getRazonSocial())) {
            throw new NegocioException("Ingrese la razón social");
        }
        if (p.getRazonSocial().length() > 150) {
            throw new NegocioException("La razón social no puede superar los 150 caracteres");
        }
        if (p.getTelefono() != null && !p.getTelefono().matches("[0-9 +()-]{6,20}")) {
            throw new NegocioException("El teléfono solo puede contener números (de 6 a 20 caracteres)");
        }
        if (p.getDireccion() != null && p.getDireccion().length() > 200) {
            throw new NegocioException("La dirección no puede superar los 200 caracteres");
        }
        if (p.getEmail() != null
                && (p.getEmail().length() > 100 || !p.getEmail().matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$"))) {
            throw new NegocioException("Ingrese un correo electrónico válido");
        }
    }

    private void verificarRucUnico(String ruc, int idActual) throws Exception {
        Proveedor existente = proveedorDAO.buscarPorRuc(ruc);
        if (existente != null && existente.getIdProveedor() != idActual) {
            String extra = existente.isEstado() ? "" : " (desactivado)";
            throw new NegocioException("El RUC ya está registrado para " + existente.getRazonSocial() + extra);
        }
    }

    /** Quita espacios; los campos opcionales vacíos se guardan como null. */
    private void normalizar(Proveedor p) {
        p.setRuc(p.getRuc() == null ? null : p.getRuc().trim());
        p.setRazonSocial(p.getRazonSocial() == null ? null : p.getRazonSocial().trim());
        p.setTelefono(Validador.vacio(p.getTelefono()) ? null : p.getTelefono().trim());
        p.setDireccion(Validador.vacio(p.getDireccion()) ? null : p.getDireccion().trim());
        p.setEmail(Validador.vacio(p.getEmail()) ? null : p.getEmail().trim());
    }
}
