package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.CompraDAO;
import com.ferrered.capa.datos.dao.ProductoDAO;
import com.ferrered.capa.datos.dao.impl.CompraDAOImpl;
import com.ferrered.capa.datos.dao.impl.ProductoDAOImpl;
import com.ferrered.capa.datos.entidades.Compra;
import com.ferrered.capa.datos.entidades.DetalleCompra;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.datos.entidades.Proveedor;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Sesion;
import com.ferrered.capa.negocio.util.Validador;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * CUS-05 Registrar compra de mercadería (RF-11, RF-12).
 * Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * Igual que en ventas, la compra se arma en memoria y se guarda completa al confirmar.
 * Supuesto acordado: el costo unitario que se ingresa INCLUYE IGV (como en las ventas).
 */
public class CompraController {

    public static final String ESTADO_REGISTRADA = "Registrada";

    private final CompraDAO compraDAO;
    private final ProductoDAO productoDAO;

    public CompraController() {
        this(new CompraDAOImpl(), new ProductoDAOImpl());
    }

    /** Constructor para pruebas unitarias. */
    public CompraController(CompraDAO compraDAO, ProductoDAO productoDAO) {
        this.compraDAO = compraDAO;
        this.productoDAO = productoDAO;
    }

    public Compra nuevaCompra() {
        Compra c = new Compra();
        c.setSubtotal(BigDecimal.ZERO.setScale(2));
        c.setImpuesto(BigDecimal.ZERO.setScale(2));
        c.setTotal(BigDecimal.ZERO.setScale(2));
        return c;
    }

    /** Busca un producto para agregarlo (lector de código de barras). */
    public Producto buscarProducto(String codigo) throws Exception {
        if (Validador.vacio(codigo)) {
            throw new NegocioException("Ingrese o escanee el código de barras");
        }
        Producto p = productoDAO.buscarPorCodigo(codigo.trim());
        if (p == null) {
            throw new NegocioException("No existe un producto con el código " + codigo.trim()
                    + ". Regístrelo primero en Productos");
        }
        if (!p.isEstado()) {
            throw new NegocioException("El producto \"" + p.getNombre() + "\" está desactivado");
        }
        return p;
    }

    /**
     * CUS-05 pasos 4-6: agrega un producto con su cantidad y costo unitario.
     * Si el producto ya está en la compra, suma la cantidad y usa el último costo ingresado.
     */
    public DetalleCompra agregarProducto(Compra compra, Producto p, int cantidad, BigDecimal costo)
            throws NegocioException {
        if (p == null) {
            throw new NegocioException("Seleccione un producto");
        }
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad debe ser mayor a 0");
        }
        if (costo == null || costo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new NegocioException("El costo unitario debe ser mayor a 0");
        }
        DetalleCompra linea = null;
        for (DetalleCompra d : compra.getDetalles()) {
            if (d.getIdProducto() == p.getIdProducto()) {
                linea = d;
            }
        }
        if (linea == null) {
            linea = new DetalleCompra();
            linea.setIdProducto(p.getIdProducto());
            linea.setCodigoBarras(p.getCodigoBarras());
            linea.setNombreProducto(p.getNombre());
            linea.setPrecioVentaActual(p.getPrecioVenta());
            linea.setCantidad(cantidad);
            compra.getDetalles().add(linea);
        } else {
            linea.setCantidad(linea.getCantidad() + cantidad);
        }
        linea.setPrecioUnitario(costo.setScale(2, RoundingMode.HALF_UP));
        calcularTotales(compra);
        return linea;
    }

    /**
     * CUS-03 "Generar Solicitud de Compra": cantidad sugerida para reponer un producto
     * hasta el doble de su stock mínimo (al menos 1 unidad).
     */
    public int cantidadSugerida(Producto p) {
        return Math.max(p.getStockMinimo() * 2 - p.getStockActual(), 1);
    }

    /**
     * Precarga la compra con los productos en alerta, usando su cantidad sugerida y su
     * último costo. Los que no tienen costo registrado (0) se omiten y se devuelven sus nombres.
     */
    public List<String> agregarSugeridos(Compra compra, List<Producto> productos) {
        List<String> omitidos = new ArrayList<>();
        for (Producto p : productos) {
            try {
                agregarProducto(compra, p, cantidadSugerida(p), p.getPrecioCompra());
            } catch (NegocioException e) {
                omitidos.add(p.getNombre());
            }
        }
        return omitidos;
    }

    public void quitarProducto(Compra compra, int indice) throws NegocioException {
        if (indice < 0 || indice >= compra.getDetalles().size()) {
            throw new NegocioException("Seleccione el producto que desea quitar");
        }
        compra.getDetalles().remove(indice);
        calcularTotales(compra);
    }

    /** Total = suma de líneas (con IGV); subtotal e IGV se separan con la tasa de 18%. */
    public void calcularTotales(Compra compra) {
        BigDecimal total = BigDecimal.ZERO;
        for (DetalleCompra d : compra.getDetalles()) {
            BigDecimal linea = d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad()))
                    .setScale(2, RoundingMode.HALF_UP);
            d.setSubtotal(linea);
            total = total.add(linea);
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = total.divide(BigDecimal.ONE.add(VentaController.TASA_IGV), 2, RoundingMode.HALF_UP);
        compra.setSubtotal(subtotal);
        compra.setImpuesto(total.subtract(subtotal));
        compra.setTotal(total);
    }

    /** Validaciones previas (la vista la usa antes de pedir confirmación). */
    public void validarCompra(Compra compra, Proveedor proveedor) throws NegocioException {
        if (proveedor == null) {
            throw new NegocioException("Seleccione el proveedor");
        }
        if (!proveedor.isEstado()) {
            throw new NegocioException("El proveedor está desactivado");
        }
        if (compra.getDetalles().isEmpty()) {
            throw new NegocioException("Agregue al menos un producto a la compra");
        }
    }

    /** CUS-05 pasos 7-9: guarda la compra, aumenta el stock y actualiza los costos. */
    public int confirmarCompra(Compra compra, Proveedor proveedor) throws Exception {
        validarCompra(compra, proveedor);
        if (Sesion.getUsuario() == null) {
            throw new NegocioException("No hay un usuario con sesión iniciada");
        }
        calcularTotales(compra);
        compra.setIdProveedor(proveedor.getIdProveedor());
        compra.setIdUsuario(Sesion.getUsuario().getIdUsuario());
        compra.setEstado(ESTADO_REGISTRADA);
        return compraDAO.registrarCompra(compra);
    }

    /**
     * Productos cuyo nuevo costo es igual o mayor a su precio de venta: se venderían sin ganancia.
     * Se muestran como aviso para que el administrador actualice el precio en Productos.
     */
    public List<String> productosSinMargen(Compra compra) {
        List<String> lista = new ArrayList<>();
        for (DetalleCompra d : compra.getDetalles()) {
            if (d.getPrecioVentaActual() != null && d.getPrecioUnitario().compareTo(d.getPrecioVentaActual()) >= 0) {
                lista.add(d.getNombreProducto() + " (costo S/ " + d.getPrecioUnitario()
                        + ", venta S/ " + d.getPrecioVentaActual() + ")");
            }
        }
        return lista;
    }
}
