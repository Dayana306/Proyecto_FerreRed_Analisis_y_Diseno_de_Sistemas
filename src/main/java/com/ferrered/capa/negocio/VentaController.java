package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.ProductoDAO;
import com.ferrered.capa.datos.dao.VentaDAO;
import com.ferrered.capa.datos.dao.impl.ProductoDAOImpl;
import com.ferrered.capa.datos.dao.impl.VentaDAOImpl;
import com.ferrered.capa.datos.entidades.Cliente;
import com.ferrered.capa.datos.entidades.Comprobante;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.MetodoPago;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.datos.entidades.Venta;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Sesion;
import com.ferrered.capa.negocio.util.Validador;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * CUS-04 Registrar venta (RF-05 a RF-09).
 * Responsable: Módulo B - Ventas y Devoluciones.
 *
 * La venta se arma en memoria (carrito) mientras el cajero escanea productos.
 * Recién al confirmar se guarda todo en la base de datos en una sola transacción.
 */
public class VentaController {

    /** IGV Perú. */
    public static final BigDecimal TASA_IGV = new BigDecimal("0.18");

    /**
     * Supuesto: el precio_venta del producto YA INCLUYE IGV (lo usual en retail).
     * Confirmar con el dueño de FerreRed; si no lo incluye, cambiar a false.
     */
    public static final boolean PRECIO_INCLUYE_IGV = true;

    public static final String BOLETA = "Boleta";
    public static final String FACTURA = "Factura";
    public static final String SERIE_BOLETA = "B001";
    public static final String SERIE_FACTURA = "F001";
    public static final String ESTADO_COMPLETADA = "Completada";

    private final VentaDAO ventaDAO;
    private final ProductoDAO productoDAO;

    public VentaController() {
        this(new VentaDAOImpl(), new ProductoDAOImpl());
    }

    /** Constructor para pruebas unitarias (permite inyectar DAOs falsos). */
    public VentaController(VentaDAO ventaDAO, ProductoDAO productoDAO) {
        this.ventaDAO = ventaDAO;
        this.productoDAO = productoDAO;
    }

    // ================================================================== carrito

    public Venta nuevaVenta() {
        Venta v = new Venta();
        v.setSubtotal(BigDecimal.ZERO.setScale(2));
        v.setImpuesto(BigDecimal.ZERO.setScale(2));
        v.setTotal(BigDecimal.ZERO.setScale(2));
        return v;
    }

    /**
     * CUS-04 pasos 3-5: agrega un producto por su código de barras.
     * Si el producto ya está en el carrito, suma la cantidad a esa línea.
     * @return la línea agregada o actualizada
     */
    public DetalleVenta agregarProducto(Venta venta, String codigo, int cantidad) throws Exception {
        if (Validador.vacio(codigo)) {
            throw new NegocioException("Ingrese o escanee el código de barras");
        }
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad debe ser mayor a 0");
        }
        Producto p = productoDAO.buscarPorCodigo(codigo.trim());
        if (p == null) {
            throw new NegocioException("No existe un producto con el código " + codigo.trim());
        }
        if (!p.isEstado()) {
            throw new NegocioException("El producto \"" + p.getNombre() + "\" está desactivado");
        }

        DetalleVenta linea = buscarLinea(venta, p.getIdProducto());
        int enCarrito = (linea == null) ? 0 : linea.getCantidad();
        if (enCarrito + cantidad > p.getStockActual()) {                          // flujo A1
            String extra = enCarrito > 0 ? " (ya agregó " + enCarrito + " en esta venta)" : "";
            throw new NegocioException("Stock insuficiente para \"" + p.getNombre() + "\". Disponible: "
                    + p.getStockActual() + extra);
        }

        if (linea == null) {
            linea = new DetalleVenta();
            linea.setIdProducto(p.getIdProducto());
            linea.setCodigoBarras(p.getCodigoBarras());
            linea.setNombreProducto(p.getNombre());
            linea.setPrecioUnitario(p.getPrecioVenta());
            linea.setCantidad(cantidad);
            venta.getDetalles().add(linea);
        } else {
            linea.setCantidad(enCarrito + cantidad);
        }
        calcularTotales(venta);
        return linea;
    }

    public void quitarProducto(Venta venta, int indice) throws NegocioException {
        if (indice < 0 || indice >= venta.getDetalles().size()) {
            throw new NegocioException("Seleccione el producto que desea quitar");
        }
        venta.getDetalles().remove(indice);
        calcularTotales(venta);
    }

    private DetalleVenta buscarLinea(Venta venta, int idProducto) {
        for (DetalleVenta d : venta.getDetalles()) {
            if (d.getIdProducto() == idProducto) {
                return d;
            }
        }
        return null;
    }

    // ================================================================== cálculos

    /** Recalcula subtotal de cada línea y subtotal/impuesto/total de la venta. */
    public void calcularTotales(Venta venta) {
        BigDecimal suma = BigDecimal.ZERO;
        for (DetalleVenta d : venta.getDetalles()) {
            BigDecimal linea = d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad()))
                    .setScale(2, RoundingMode.HALF_UP);
            d.setSubtotal(linea);
            suma = suma.add(linea);
        }
        BigDecimal subtotal, igv, total;
        if (PRECIO_INCLUYE_IGV) {
            total = suma.setScale(2, RoundingMode.HALF_UP);
            subtotal = total.divide(BigDecimal.ONE.add(TASA_IGV), 2, RoundingMode.HALF_UP);
            igv = total.subtract(subtotal);
        } else {
            subtotal = suma.setScale(2, RoundingMode.HALF_UP);
            igv = subtotal.multiply(TASA_IGV).setScale(2, RoundingMode.HALF_UP);
            total = subtotal.add(igv);
        }
        venta.setSubtotal(subtotal);
        venta.setImpuesto(igv);
        venta.setTotal(total);
    }

    /** CUS-04 A2: el monto recibido en efectivo no puede ser menor al total. Devuelve el vuelto. */
    public BigDecimal validarPago(BigDecimal total, BigDecimal montoRecibido) throws NegocioException {
        if (montoRecibido == null || montoRecibido.compareTo(total) < 0) {
            BigDecimal falta = total.subtract(montoRecibido == null ? BigDecimal.ZERO : montoRecibido);
            throw new NegocioException("Pago insuficiente. Saldo pendiente: S/ " + falta);
        }
        return montoRecibido.subtract(total);
    }

    public boolean esEfectivo(MetodoPago mp) {
        return mp != null && "Efectivo".equalsIgnoreCase(mp.getNombre());
    }

    // ================================================================== confirmación

    /** Reglas previas a guardar. Package-private para probarlas sin base de datos. */
    void validarVenta(Venta venta, Cliente cliente, MetodoPago metodo, String tipo) throws NegocioException {
        if (venta.getDetalles().isEmpty()) {
            throw new NegocioException("Agregue al menos un producto a la venta");
        }
        if (cliente == null) {
            throw new NegocioException("Seleccione un cliente");
        }
        if (metodo == null) {
            throw new NegocioException("Seleccione el método de pago");
        }
        if (!BOLETA.equals(tipo) && !FACTURA.equals(tipo)) {
            throw new NegocioException("Seleccione el tipo de comprobante");
        }
        if (FACTURA.equals(tipo) && !Validador.esRuc(cliente.getDniRuc())) {
            throw new NegocioException("Para emitir factura el cliente debe tener RUC (11 dígitos)");
        }
    }

    /**
     * CUS-04 pasos 6-9: valida, guarda la venta y emite el comprobante.
     * @param montoRecibido solo se usa si el pago es en efectivo
     * @return el comprobante emitido (con su número correlativo)
     */
    public Comprobante confirmarVenta(Venta venta, Cliente cliente, MetodoPago metodo, String tipo,
                                      BigDecimal montoRecibido) throws Exception {
        validarVenta(venta, cliente, metodo, tipo);
        if (Sesion.getUsuario() == null) {
            throw new NegocioException("No hay un usuario con sesión iniciada");
        }
        calcularTotales(venta);
        if (esEfectivo(metodo)) {
            validarPago(venta.getTotal(), montoRecibido);
        }

        venta.setIdCliente(cliente.getIdCliente());
        venta.setIdUsuario(Sesion.getUsuario().getIdUsuario());
        venta.setIdMetodoPago(metodo.getIdMetodoPago());
        venta.setEstado(ESTADO_COMPLETADA);

        Comprobante c = new Comprobante();
        c.setTipo(tipo);
        c.setSerie(serieDe(tipo));
        c.setEstado("Emitido");

        try {
            ventaDAO.registrarVenta(venta, c);
        } catch (IllegalStateException ex) {
            // Otro cajero vendió el mismo producto mientras se armaba esta venta
            throw new NegocioException(ex.getMessage());
        }
        return c;
    }

    // ================================================================== datos de apoyo

    public List<MetodoPago> listarMetodosPago() throws Exception {
        return ventaDAO.listarMetodosPago();
    }

    /** Número que tendrá el próximo comprobante, para mostrarlo antes de confirmar. */
    public String siguienteComprobante(String tipo) throws Exception {
        String serie = serieDe(tipo);
        return serie + "-" + ventaDAO.siguienteNumeroComprobante(serie);
    }

    public String serieDe(String tipo) {
        return FACTURA.equals(tipo) ? SERIE_FACTURA : SERIE_BOLETA;
    }
}
