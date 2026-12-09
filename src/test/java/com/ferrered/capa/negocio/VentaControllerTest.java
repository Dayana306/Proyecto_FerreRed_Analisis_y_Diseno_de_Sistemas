package com.ferrered.capa.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ferrered.capa.datos.dao.ProductoDAO;
import com.ferrered.capa.datos.entidades.Cliente;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.MetodoPago;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.datos.entidades.Venta;
import com.ferrered.capa.negocio.util.NegocioException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de CUS-04 (sección 3.9.3 del informe). No necesitan base de datos:
 * se usa un ProductoDAO falso con productos en memoria.
 */
class VentaControllerTest {

    /** ProductoDAO en memoria: solo buscarPorCodigo() se usa en estas pruebas. */
    static class ProductoDAOFalso implements ProductoDAO {
        final Map<String, Producto> productos = new HashMap<>();

        void agregar(int id, String codigo, String nombre, String precio, int stock, boolean activo) {
            Producto p = new Producto();
            p.setIdProducto(id);
            p.setCodigoBarras(codigo);
            p.setNombre(nombre);
            p.setPrecioVenta(new BigDecimal(precio));
            p.setStockActual(stock);
            p.setEstado(activo);
            productos.put(codigo, p);
        }

        @Override public Producto buscarPorCodigo(String codigo) { return productos.get(codigo); }
        @Override public List<Producto> buscar(String texto, Integer idCategoria) { return List.of(); }
        @Override public int insertarConInventario(Producto p, int stock, int minimo) { return 0; }
        @Override public int insertar(Producto p) { return 0; }
        @Override public boolean actualizar(Producto p) { return false; }
        @Override public boolean desactivar(int id) { return false; }
        @Override public Producto buscarPorId(int id) { return null; }
        @Override public List<Producto> listar() { return List.of(); }
    }

    private VentaController controller;
    private Venta venta;

    @BeforeEach
    void preparar() {
        ProductoDAOFalso dao = new ProductoDAOFalso();
        dao.agregar(1, "111", "Martillo", "27.00", 5, true);
        dao.agregar(2, "222", "Desarmador", "8.00", 3, true);
        dao.agregar(3, "333", "Producto descontinuado", "10.00", 10, false);
        controller = new VentaController(null, dao);
        venta = controller.nuevaVenta();
    }

    private DetalleVenta item(String precio, int cant) {
        DetalleVenta d = new DetalleVenta();
        d.setPrecioUnitario(new BigDecimal(precio));
        d.setCantidad(cant);
        return d;
    }

    private Cliente cliente(String documento) {
        Cliente c = new Cliente();
        c.setIdCliente(1);
        c.setDniRuc(documento);
        return c;
    }

    private MetodoPago efectivo() {
        MetodoPago m = new MetodoPago();
        m.setIdMetodoPago(1);
        m.setNombre("Efectivo");
        return m;
    }

    // ---------------------------------------------------------------- cálculos

    @Test
    void calculaTotalesConIgvIncluido() {
        Venta v = new Venta();
        v.getDetalles().add(item("11.80", 2));   // 23.60
        v.getDetalles().add(item("5.90", 1));    //  5.90
        controller.calcularTotales(v);
        assertEquals(new BigDecimal("29.50"), v.getTotal());
        assertEquals(new BigDecimal("25.00"), v.getSubtotal());
        assertEquals(new BigDecimal("4.50"), v.getImpuesto());
    }

    @Test
    void rechazaPagoInsuficiente() {
        assertThrows(NegocioException.class,
                () -> controller.validarPago(new BigDecimal("50.00"), new BigDecimal("40.00")));
    }

    @Test
    void calculaVuelto() throws Exception {
        assertEquals(new BigDecimal("10.00"),
                controller.validarPago(new BigDecimal("40.00"), new BigDecimal("50.00")));
    }

    // ---------------------------------------------------------------- carrito

    @Test
    void agregaProductoYCalculaTotal() throws Exception {
        controller.agregarProducto(venta, "111", 2);
        assertEquals(1, venta.getDetalles().size());
        assertEquals(new BigDecimal("54.00"), venta.getTotal());
    }

    @Test
    void mismoProductoSeSumaEnLaMismaLinea() throws Exception {
        controller.agregarProducto(venta, "111", 1);
        controller.agregarProducto(venta, "111", 2);
        assertEquals(1, venta.getDetalles().size());
        assertEquals(3, venta.getDetalles().get(0).getCantidad());
    }

    @Test
    void rechazaStockInsuficiente() {
        NegocioException ex = assertThrows(NegocioException.class,
                () -> controller.agregarProducto(venta, "222", 4));
        assertTrue(ex.getMessage().contains("Disponible: 3"));
    }

    @Test
    void stockConsideraLoQueYaEstaEnElCarrito() throws Exception {
        controller.agregarProducto(venta, "222", 2);
        assertThrows(NegocioException.class, () -> controller.agregarProducto(venta, "222", 2));
        assertEquals(2, venta.getDetalles().get(0).getCantidad());   // el carrito no cambió
    }

    @Test
    void rechazaCodigoInexistente() {
        assertThrows(NegocioException.class, () -> controller.agregarProducto(venta, "999", 1));
    }

    @Test
    void rechazaProductoDesactivado() {
        assertThrows(NegocioException.class, () -> controller.agregarProducto(venta, "333", 1));
    }

    @Test
    void quitarProductoRecalculaTotal() throws Exception {
        controller.agregarProducto(venta, "111", 1);
        controller.agregarProducto(venta, "222", 1);
        controller.quitarProducto(venta, 0);
        assertEquals(new BigDecimal("8.00"), venta.getTotal());
    }

    // ---------------------------------------------------------------- confirmación

    @Test
    void rechazaVentaVacia() {
        assertThrows(NegocioException.class,
                () -> controller.validarVenta(venta, cliente(null), efectivo(), VentaController.BOLETA));
    }

    @Test
    void facturaExigeRuc() throws Exception {
        controller.agregarProducto(venta, "111", 1);
        NegocioException ex = assertThrows(NegocioException.class,
                () -> controller.validarVenta(venta, cliente("45678912"), efectivo(), VentaController.FACTURA));
        assertEquals("Para emitir factura el cliente debe tener RUC (11 dígitos)", ex.getMessage());
    }

    @Test
    void boletaAClienteVariosEsValida() throws Exception {
        controller.agregarProducto(venta, "111", 1);
        controller.validarVenta(venta, cliente(null), efectivo(), VentaController.BOLETA);
    }
}
