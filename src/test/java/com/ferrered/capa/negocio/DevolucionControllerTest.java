package com.ferrered.capa.negocio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.Venta;
import com.ferrered.capa.negocio.util.NegocioException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de CUS-07 (devolución / anulación). No necesitan base de datos.
 */
class DevolucionControllerTest {

    private DevolucionController controller;
    private Venta venta;

    @BeforeEach
    void preparar() {
        controller = new DevolucionController(null, null, null);
        venta = new Venta();
        venta.setEstado("Completada");
        venta.getDetalles().add(linea(1, "Martillo", "27.00", 2));
        venta.getDetalles().add(linea(2, "Desarmador", "8.00", 3));
    }

    private DetalleVenta linea(int id, String nombre, String precio, int cantidad) {
        DetalleVenta d = new DetalleVenta();
        d.setIdProducto(id);
        d.setNombreProducto(nombre);
        d.setPrecioUnitario(new BigDecimal(precio));
        d.setCantidad(cantidad);
        return d;
    }

    @Test
    void normalizaNumeroDeComprobante() throws Exception {
        assertArrayEquals(new String[]{"B001", "00000015"}, controller.separarComprobante("b001-15"));
        assertArrayEquals(new String[]{"F001", "00000001"}, controller.separarComprobante("F001 00000001"));
    }

    @Test
    void rechazaComprobanteMalEscrito() {
        assertThrows(NegocioException.class, () -> controller.separarComprobante("12345"));
    }

    @Test
    void ventaAnuladaNoSePuedeProcesar() {
        venta.setEstado("Anulada");
        NegocioException ex = assertThrows(NegocioException.class, () -> controller.validarEstado(venta));
        assertEquals("La venta seleccionada ya se encuentra anulada", ex.getMessage());
    }

    @Test
    void soloUnaDevolucionParcialPorVenta() {
        venta.setEstado("Devuelta parcial");
        assertThrows(NegocioException.class, () -> controller.validarEstado(venta));
    }

    @Test
    void anulacionTotalDevuelveTodo() throws Exception {
        List<DetalleVenta> items = controller.calcularItems(venta, true, null);
        assertEquals(2, items.get(0).getCantidad());
        assertEquals(3, items.get(1).getCantidad());
        assertEquals(new BigDecimal("78.00"), controller.calcularMonto(items));
    }

    @Test
    void devolucionParcialCalculaMonto() throws Exception {
        List<DetalleVenta> items = controller.calcularItems(venta, false, List.of(0, 2));
        assertEquals(new BigDecimal("16.00"), controller.calcularMonto(items));
        assertFalse(controller.devuelveTodo(venta, items));
    }

    @Test
    void rechazaDevolverMasDeLoVendido() {
        NegocioException ex = assertThrows(NegocioException.class,
                () -> controller.calcularItems(venta, false, List.of(3, 0)));
        assertTrue(ex.getMessage().contains("no puede superar la vendida (2)"));
    }

    @Test
    void rechazaDevolucionSinProductos() {
        assertThrows(NegocioException.class, () -> controller.calcularItems(venta, false, List.of(0, 0)));
    }

    @Test
    void parcialConTodasLasUnidadesEsAnulacionTotal() throws Exception {
        List<DetalleVenta> items = controller.calcularItems(venta, false, List.of(2, 3));
        assertTrue(controller.devuelveTodo(venta, items));
    }
}
