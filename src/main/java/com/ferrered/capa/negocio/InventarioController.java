package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.CategoriaDAO;
import com.ferrered.capa.datos.dao.InventarioDAO;
import com.ferrered.capa.datos.dao.impl.CategoriaDAOImpl;
import com.ferrered.capa.datos.dao.impl.InventarioDAOImpl;
import com.ferrered.capa.datos.entidades.Categoria;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Sesion;
import java.util.List;

/**
 * CUS-03 Consultar alertas de stock mínimo (RF-03, RF-04).
 * Responsable: Módulo C - Compras, Inventario y Reportes.
 */
public class InventarioController {

    /** Mensaje del flujo alternativo A1 de CUS-03. */
    public static final String SIN_ALERTAS = "Todos los productos cuentan con niveles de stock óptimos";

    private final InventarioDAO inventarioDAO;
    private final CategoriaDAO categoriaDAO;

    public InventarioController() {
        this(new InventarioDAOImpl(), new CategoriaDAOImpl());
    }

    /** Constructor para pruebas unitarias. */
    public InventarioController(InventarioDAO inventarioDAO, CategoriaDAO categoriaDAO) {
        this.inventarioDAO = inventarioDAO;
        this.categoriaDAO = categoriaDAO;
    }

    public List<Categoria> listarCategorias() throws Exception {
        return categoriaDAO.listar();
    }

    /**
     * CUS-03 pasos 2-4: productos en nivel crítico, del más urgente al menos urgente.
     * Una lista vacía corresponde al flujo A1 (mostrar SIN_ALERTAS).
     */
    public List<Producto> listarAlertas(String filtro, Integer idCategoria) throws Exception {
        return inventarioDAO.listarAlertasStock(filtro, idCategoria);
    }

    /** Unidades que faltan para llegar al stock mínimo (0 si ya está justo en el mínimo). */
    public int faltante(Producto p) {
        return Math.max(p.getStockMinimo() - p.getStockActual(), 0);
    }

    /** Nivel para mostrar en la tabla: sin stock es lo más urgente. */
    public String nivel(Producto p) {
        if (p.getStockActual() == 0) {
            return "Agotado";
        }
        return p.getStockActual() < p.getStockMinimo() ? "Bajo el mínimo" : "En el mínimo";
    }

    /** Solo el administrador puede generar la solicitud de compra (el cajero solo consulta). */
    public boolean puedeGenerarSolicitud() {
        return Sesion.esAdmin();
    }

    public boolean actualizarStockMinimo(int idProducto, int stockMinimo) throws Exception {
        if (stockMinimo < 0) {
            throw new NegocioException("El stock mínimo no puede ser negativo");
        }
        return inventarioDAO.actualizarStockMinimo(idProducto, stockMinimo);
    }
}
