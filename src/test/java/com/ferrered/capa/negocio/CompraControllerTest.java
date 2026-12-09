package com.ferrered.capa.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ferrered.capa.datos.entidades.Compra;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.datos.entidades.Proveedor;
import com.ferrered.capa.negocio.util.NegocioException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Pruebas unitarias de CUS-05 (compras). No necesitan base de datos. */
class CompraControllerTest {

    private CompraController controller;
    private Compra compra;

    @BeforeEach
    void preparar() {
        controller = new CompraController(null, null);
        compra = controller.nuevaCompra();
    }

    private Producto producto(int id, String nombre, String costo, String venta, int stock, int minimo) {
        Producto p = new Producto();
        p.setIdProducto(id);
        p.setNombre(nombre);
        p.setPrecioCompra(new BigDecimal(costo));
        p.setPrecioVenta(new BigDecimal(venta));
        p.setStockActual(stock);
        p.setStockMinimo(minimo);
        p.setEstado(true);
        return p;
    }

    private Proveedor proveedor(boolean activo) {
        Proveedor p = new Proveedor();
        p.setIdProveedor(1);
        p.setRazonSocial("Distribuidora Ferretera SAC");
        p.setEstado(activo);
        return p;
    }

    @Test
    void calculaTotalConIgvIncluido() throws Exception {
        controller.agregarProducto(compra, producto(1, "Martillo", "18.00", "27.00", 15, 5), 10, new BigDecimal("11.80"));
        assertEquals(new BigDecimal("118.00"), compra.getTotal());
        assertEquals(new BigDecimal("100.00"), compra.getSubtotal());
        assertEquals(new BigDecimal("18.00"), compra.getImpuesto());
    }

    @Test
    void mismoProductoSumaCantidadYUsaUltimoCosto() throws Exception {
        Producto p = producto(1, "Martillo", "18.00", "27.00", 15, 5);
        controller.agregarProducto(compra, p, 5, new BigDecimal("18.00"));
        controller.agregarProducto(compra, p, 3, new BigDecimal("19.00"));
        assertEquals(1, compra.getDetalles().size());
        assertEquals(8, compra.getDetalles().get(0).getCantidad());
        assertEquals(new BigDecimal("19.00"), compra.getDetalles().get(0).getPrecioUnitario());
    }

    @Test
    void rechazaCostoCero() {
        assertThrows(NegocioException.class, () -> controller.agregarProducto(compra,
                producto(1, "Martillo", "18.00", "27.00", 15, 5), 1, BigDecimal.ZERO));
    }

    @Test
    void rechazaCantidadCero() {
        assertThrows(NegocioException.class, () -> controller.agregarProducto(compra,
                producto(1, "Martillo", "18.00", "27.00", 15, 5), 0, new BigDecimal("18.00")));
    }

    @Test
    void exigeProveedor() throws Exception {
        controller.agregarProducto(compra, producto(1, "Martillo", "18.00", "27.00", 15, 5), 1, new BigDecimal("18.00"));
        assertThrows(NegocioException.class, () -> controller.validarCompra(compra, null));
    }

    @Test
    void rechazaProveedorDesactivado() throws Exception {
        controller.agregarProducto(compra, producto(1, "Martillo", "18.00", "27.00", 15, 5), 1, new BigDecimal("18.00"));
        assertThrows(NegocioException.class, () -> controller.validarCompra(compra, proveedor(false)));
    }

    @Test
    void rechazaCompraVacia() {
        assertThrows(NegocioException.class, () -> controller.validarCompra(compra, proveedor(true)));
    }

    @Test
    void cantidadSugeridaLlegaAlDobleDelMinimo() {
        assertEquals(18, controller.cantidadSugerida(producto(5, "Tubo PVC", "6.00", "9.50", 2, 10)));
        assertEquals(1, controller.cantidadSugerida(producto(6, "Cable", "1.20", "2.00", 10, 5)));
    }

    @Test
    void sugeridosSinCostoSeOmiten() {
        List<String> omitidos = controller.agregarSugeridos(compra, List.of(
                producto(5, "Tubo PVC", "6.00", "9.50", 2, 10),
                producto(7, "Producto sin costo", "0.00", "5.00", 0, 3)));
        assertEquals(1, compra.getDetalles().size());
        assertEquals(List.of("Producto sin costo"), omitidos);
    }

    @Test
    void avisaCostoMayorAlPrecioDeVenta() throws Exception {
        controller.agregarProducto(compra, producto(1, "Martillo", "18.00", "27.00", 15, 5), 1, new BigDecimal("28.00"));
        assertTrue(controller.productosSinMargen(compra).get(0).startsWith("Martillo"));
    }
}
