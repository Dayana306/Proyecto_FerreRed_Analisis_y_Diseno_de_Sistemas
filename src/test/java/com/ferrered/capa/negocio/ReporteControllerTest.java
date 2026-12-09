package com.ferrered.capa.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ferrered.capa.datos.dto.FilaReporte;
import com.ferrered.capa.datos.dto.FiltroReporte;
import com.ferrered.capa.datos.dto.ResumenReporte;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.negocio.util.NegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Pruebas unitarias de CUS-06 (reportes) y CUS-03 (alertas). No necesitan base de datos. */
class ReporteControllerTest {

    private final ReporteController controller = new ReporteController(null, null, null, null);

    private FilaReporte fila(int idVenta, int cantidad, String subtotal, String ganancia) {
        FilaReporte f = new FilaReporte();
        f.setIdVenta(idVenta);
        f.setCantidad(cantidad);
        f.setSubtotal(new BigDecimal(subtotal));
        f.setGanancia(new BigDecimal(ganancia));
        return f;
    }

    @Test
    void rechazaFechaInicioPosteriorAFin() {
        FiltroReporte f = new FiltroReporte();
        f.setInicio(LocalDate.of(2026, 12, 10));
        f.setFin(LocalDate.of(2026, 12, 1));
        NegocioException ex = assertThrows(NegocioException.class, () -> controller.validarFiltro(f));
        assertEquals("La fecha de inicio no puede ser posterior a la fecha de fin", ex.getMessage());
    }

    @Test
    void calculaResumenConDevoluciones() {
        List<FilaReporte> filas = List.of(
                fila(1, 2, "54.00", "18.00"),
                fila(1, 1, "9.50", "3.50"),
                fila(2, 1, "31.00", "5.00"));
        ResumenReporte r = controller.calcularResumen(filas, new BigDecimal("27.00"));
        assertEquals(2, r.getCantidadVentas());
        assertEquals(4, r.getUnidades());
        assertEquals(new BigDecimal("94.50"), r.getTotalVendido());
        assertEquals(new BigDecimal("67.50"), r.getTotalNeto());
        assertEquals(new BigDecimal("57.20"), r.getOpGravada());
        assertEquals(new BigDecimal("10.30"), r.getIgv());
        assertEquals(new BigDecimal("26.50"), r.getGananciaEstimada());
    }

    @Test
    void conFiltroDeCategoriaNoDescuentaDevoluciones() {
        ResumenReporte r = controller.calcularResumen(List.of(fila(1, 1, "31.00", "5.00")), null);
        assertNull(r.getDevoluciones());
        assertEquals(new BigDecimal("31.00"), r.getTotalNeto());
    }

    @Test
    void csvEscapaComillasYPuntoYComa() {
        assertEquals("\"Tubo PVC 1/2\"\" x 3 m\"", controller.csv("Tubo PVC 1/2\" x 3 m"));
        assertEquals("\"A;B\"", controller.csv("A;B"));
        assertEquals("Martillo", controller.csv("Martillo"));
    }

    // ---------------------------------------------------------------- CUS-03

    @Test
    void nivelYFaltanteDeAlertas() {
        InventarioController inv = new InventarioController(null, null);
        Producto p = new Producto();
        p.setStockActual(2);
        p.setStockMinimo(10);
        assertEquals(8, inv.faltante(p));
        assertEquals("Bajo el mínimo", inv.nivel(p));
        p.setStockActual(0);
        assertEquals("Agotado", inv.nivel(p));
        p.setStockActual(10);
        assertEquals("En el mínimo", inv.nivel(p));
        assertEquals(0, inv.faltante(p));
    }
}
