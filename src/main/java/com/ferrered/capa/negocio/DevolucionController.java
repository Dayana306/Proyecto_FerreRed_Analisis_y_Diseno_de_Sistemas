package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.ClienteDAO;
import com.ferrered.capa.datos.dao.DevolucionDAO;
import com.ferrered.capa.datos.dao.VentaDAO;
import com.ferrered.capa.datos.dao.impl.ClienteDAOImpl;
import com.ferrered.capa.datos.dao.impl.DevolucionDAOImpl;
import com.ferrered.capa.datos.dao.impl.VentaDAOImpl;
import com.ferrered.capa.datos.entidades.Cliente;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.Devolucion;
import com.ferrered.capa.datos.entidades.Venta;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Sesion;
import com.ferrered.capa.negocio.util.Validador;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * CUS-07 Procesar devolución / anulación (RF-15).
 * Responsable: Módulo B - Ventas y Devoluciones.
 *
 * Reglas acordadas por el grupo:
 *  - Anulación total: devuelve todo el stock y anula el comprobante.
 *  - Devolución parcial: se elige cuántas unidades de cada producto se devuelven.
 *  - Cada venta admite UNA sola operación (anulación o devolución parcial), porque el
 *    modelo de datos no guarda el detalle de lo devuelto.
 */
public class DevolucionController {

    public static final String ANULADA = "Anulada";
    public static final String DEVUELTA_PARCIAL = "Devuelta parcial";
    /** La columna motivo es VARCHAR(200); se reservan 25 caracteres para el prefijo del tipo. */
    public static final int MAX_MOTIVO = 175;

    private final DevolucionDAO devolucionDAO;
    private final VentaDAO ventaDAO;
    private final ClienteDAO clienteDAO;

    public DevolucionController() {
        this(new DevolucionDAOImpl(), new VentaDAOImpl(), new ClienteDAOImpl());
    }

    /** Constructor para pruebas unitarias. */
    public DevolucionController(DevolucionDAO devolucionDAO, VentaDAO ventaDAO, ClienteDAO clienteDAO) {
        this.devolucionDAO = devolucionDAO;
        this.ventaDAO = ventaDAO;
        this.clienteDAO = clienteDAO;
    }

    // ================================================================== búsqueda

    /**
     * Busca la venta por su comprobante. Acepta "B001-00000001", "b001-1" o "B001 1".
     * Lanza el flujo A1 si la venta ya fue anulada o ya tuvo una devolución.
     */
    public Venta buscarVenta(String comprobante) throws Exception {
        String[] partes = separarComprobante(comprobante);
        Venta v = ventaDAO.buscarPorComprobante(partes[0], partes[1]);
        if (v == null) {
            throw new NegocioException("No se encontró el comprobante " + partes[0] + "-" + partes[1]);
        }
        validarEstado(v);
        return v;
    }

    public Cliente obtenerCliente(Venta v) throws Exception {
        return clienteDAO.buscarPorId(v.getIdCliente());
    }

    /** Separa y normaliza serie y número: "b001-15" → ["B001", "00000015"]. */
    String[] separarComprobante(String texto) throws NegocioException {
        String formato = "Ingrese el comprobante con el formato B001-00000001";
        if (Validador.vacio(texto)) {
            throw new NegocioException(formato);
        }
        String[] partes = texto.trim().toUpperCase().split("[-\\s]+");
        if (partes.length != 2 || !partes[0].matches("[BF]\\d{3}") || !partes[1].matches("\\d{1,8}")) {
            throw new NegocioException(formato);
        }
        return new String[]{partes[0], String.format("%08d", Integer.parseInt(partes[1]))};
    }

    /** CUS-07 A1: la venta debe seguir "Completada". */
    void validarEstado(Venta v) throws NegocioException {
        if (ANULADA.equals(v.getEstado())) {
            throw new NegocioException("La venta seleccionada ya se encuentra anulada");
        }
        if (DEVUELTA_PARCIAL.equals(v.getEstado())) {
            throw new NegocioException("Esta venta ya tuvo una devolución parcial. Solo se permite una por venta");
        }
    }

    // ================================================================== cálculo

    /**
     * Arma la lista de unidades a devolver.
     * @param cantidades unidades a devolver por línea, en el mismo orden que venta.getDetalles()
     *                   (se ignora si es anulación total)
     */
    List<DetalleVenta> calcularItems(Venta v, boolean anulacionTotal, List<Integer> cantidades)
            throws NegocioException {
        List<DetalleVenta> items = new ArrayList<>();
        boolean alguno = false;
        for (int i = 0; i < v.getDetalles().size(); i++) {
            DetalleVenta vendido = v.getDetalles().get(i);
            int devolver = anulacionTotal ? vendido.getCantidad()
                    : (cantidades == null || i >= cantidades.size() || cantidades.get(i) == null ? 0 : cantidades.get(i));
            if (devolver < 0) {
                throw new NegocioException("La cantidad a devolver de \"" + vendido.getNombreProducto()
                        + "\" no puede ser negativa");
            }
            if (devolver > vendido.getCantidad()) {                              // CUS-07 A2
                throw new NegocioException("La cantidad a devolver de \"" + vendido.getNombreProducto()
                        + "\" no puede superar la vendida (" + vendido.getCantidad() + ")");
            }
            alguno |= devolver > 0;

            DetalleVenta item = new DetalleVenta();
            item.setIdProducto(vendido.getIdProducto());
            item.setNombreProducto(vendido.getNombreProducto());
            item.setCodigoBarras(vendido.getCodigoBarras());
            item.setPrecioUnitario(vendido.getPrecioUnitario());
            item.setCantidad(devolver);
            item.setSubtotal(vendido.getPrecioUnitario().multiply(BigDecimal.valueOf(devolver))
                    .setScale(2, RoundingMode.HALF_UP));
            items.add(item);
        }
        if (!alguno) {
            throw new NegocioException("Indique al menos un producto a devolver");
        }
        return items;
    }

    /** Monto a devolver al cliente (los precios ya incluyen IGV). */
    public BigDecimal calcularMonto(List<DetalleVenta> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (DetalleVenta d : items) {
            total = total.add(d.getSubtotal());
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /** Vista previa del monto mientras el usuario elige cantidades (no lanza errores). */
    public BigDecimal montoPrevio(Venta v, boolean anulacionTotal, List<Integer> cantidades) {
        try {
            return calcularMonto(calcularItems(v, anulacionTotal, cantidades));
        } catch (NegocioException e) {
            return BigDecimal.ZERO.setScale(2);
        }
    }

    /** true si la devolución parcial en realidad devuelve todo lo vendido. */
    boolean devuelveTodo(Venta v, List<DetalleVenta> items) {
        for (int i = 0; i < v.getDetalles().size(); i++) {
            if (items.get(i).getCantidad() != v.getDetalles().get(i).getCantidad()) {
                return false;
            }
        }
        return true;
    }

    // ================================================================== proceso

    /**
     * CUS-07 pasos 5-8: registra la anulación o devolución parcial.
     * Si una devolución parcial incluye todas las unidades, se registra como anulación total.
     */
    public Devolucion procesar(Venta v, boolean anulacionTotal, List<Integer> cantidades, String motivo)
            throws Exception {
        if (Validador.vacio(motivo)) {
            throw new NegocioException("Ingrese el motivo de la devolución o anulación");
        }
        if (motivo.trim().length() > MAX_MOTIVO) {
            throw new NegocioException("El motivo no puede superar los " + MAX_MOTIVO + " caracteres");
        }
        if (Sesion.getUsuario() == null) {
            throw new NegocioException("No hay un usuario con sesión iniciada");
        }

        // Se vuelve a leer la venta por si otro usuario la procesó mientras tanto
        Venta actual = ventaDAO.buscarPorId(v.getIdVenta());
        if (actual == null) {
            throw new NegocioException("La venta ya no existe");
        }
        validarEstado(actual);

        List<DetalleVenta> items = calcularItems(actual, anulacionTotal, cantidades);
        boolean total = anulacionTotal || devuelveTodo(actual, items);

        Devolucion d = new Devolucion();
        d.setIdVenta(actual.getIdVenta());
        d.setIdUsuario(Sesion.getUsuario().getIdUsuario());
        d.setMotivo((total ? "[Anulación total] " : "[Devolución parcial] ") + motivo.trim());
        d.setMonto(calcularMonto(items));
        d.setEstado("Procesada");

        try {
            devolucionDAO.registrarDevolucion(d, items, total);
        } catch (IllegalStateException ex) {
            throw new NegocioException(ex.getMessage());
        }
        v.setEstado(total ? ANULADA : DEVUELTA_PARCIAL);
        return d;
    }
}
