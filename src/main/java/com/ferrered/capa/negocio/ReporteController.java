package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.CategoriaDAO;
import com.ferrered.capa.datos.dao.ReporteDAO;
import com.ferrered.capa.datos.dao.UsuarioDAO;
import com.ferrered.capa.datos.dao.VentaDAO;
import com.ferrered.capa.datos.dao.impl.CategoriaDAOImpl;
import com.ferrered.capa.datos.dao.impl.ReporteDAOImpl;
import com.ferrered.capa.datos.dao.impl.UsuarioDAOImpl;
import com.ferrered.capa.datos.dao.impl.VentaDAOImpl;
import com.ferrered.capa.datos.dto.FilaReporte;
import com.ferrered.capa.datos.dto.FiltroReporte;
import com.ferrered.capa.datos.dto.ProductoVendido;
import com.ferrered.capa.datos.dto.ResultadoReporte;
import com.ferrered.capa.datos.dto.ResumenReporte;
import com.ferrered.capa.datos.entidades.Categoria;
import com.ferrered.capa.datos.entidades.MetodoPago;
import com.ferrered.capa.datos.entidades.Usuario;
import com.ferrered.capa.negocio.util.NegocioException;
import java.io.BufferedWriter;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * CUS-06 Generar reporte de ventas (RF-14).
 * Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * Reglas acordadas:
 *  - Las ventas anuladas no se cuentan.
 *  - Total neto = total vendido - devoluciones parciales (de las ventas del rango).
 *  - Con filtro de categoría no se descuentan devoluciones, porque la devolución parcial
 *    no guarda qué productos se devolvieron.
 *  - La ganancia estimada usa el precio de compra ACTUAL de cada producto.
 */
public class ReporteController {

    public static final int TOP_PRODUCTOS = 10;
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReporteDAO reporteDAO;
    private final UsuarioDAO usuarioDAO;
    private final VentaDAO ventaDAO;
    private final CategoriaDAO categoriaDAO;

    public ReporteController() {
        this(new ReporteDAOImpl(), new UsuarioDAOImpl(), new VentaDAOImpl(), new CategoriaDAOImpl());
    }

    /** Constructor para pruebas unitarias. */
    public ReporteController(ReporteDAO reporteDAO, UsuarioDAO usuarioDAO, VentaDAO ventaDAO,
                             CategoriaDAO categoriaDAO) {
        this.reporteDAO = reporteDAO;
        this.usuarioDAO = usuarioDAO;
        this.ventaDAO = ventaDAO;
        this.categoriaDAO = categoriaDAO;
    }

    // ================================================================== datos para los filtros

    public List<Usuario> listarUsuarios() throws Exception {
        return usuarioDAO.listar();
    }

    public List<MetodoPago> listarMetodosPago() throws Exception {
        return ventaDAO.listarMetodosPago();
    }

    public List<Categoria> listarCategorias() throws Exception {
        return categoriaDAO.listar();
    }

    // ================================================================== reporte

    /** CUS-06 A2: rango de fechas válido. Package-private para JUnit. */
    void validarFiltro(FiltroReporte f) throws NegocioException {
        if (f.getInicio() == null || f.getFin() == null) {
            throw new NegocioException("Seleccione la fecha de inicio y la fecha de fin");
        }
        if (f.getInicio().isAfter(f.getFin())) {
            throw new NegocioException("La fecha de inicio no puede ser posterior a la fecha de fin");
        }
    }

    /**
     * CUS-06 pasos 3-6. Si no hay ventas en el rango lanza el flujo A1.
     */
    public ResultadoReporte generar(FiltroReporte f) throws Exception {
        validarFiltro(f);
        List<FilaReporte> filas = reporteDAO.ventasPorRango(f);
        if (filas.isEmpty()) {
            throw new NegocioException("No se encontraron ventas en el rango y filtros seleccionados");
        }
        boolean porCategoria = f.getIdCategoria() != null && f.getIdCategoria() > 0;
        BigDecimal devoluciones = porCategoria ? null : reporteDAO.devolucionesParciales(f);

        ResultadoReporte r = new ResultadoReporte();
        r.setFiltro(f);
        r.setFilas(filas);
        r.setResumen(calcularResumen(filas, devoluciones));
        r.setMasVendidos(reporteDAO.productosMasVendidos(f, TOP_PRODUCTOS));
        return r;
    }

    /** Totales del reporte. Package-private para probarlo con JUnit sin base de datos. */
    ResumenReporte calcularResumen(List<FilaReporte> filas, BigDecimal devoluciones) {
        Set<Integer> ventas = new HashSet<>();
        int unidades = 0;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal ganancia = BigDecimal.ZERO;
        for (FilaReporte f : filas) {
            ventas.add(f.getIdVenta());
            unidades += f.getCantidad();
            total = total.add(f.getSubtotal());
            ganancia = ganancia.add(f.getGanancia());
        }
        BigDecimal neto = (devoluciones == null) ? total : total.subtract(devoluciones);
        BigDecimal opGravada = neto.divide(BigDecimal.ONE.add(VentaController.TASA_IGV), 2, RoundingMode.HALF_UP);

        ResumenReporte r = new ResumenReporte();
        r.setCantidadVentas(ventas.size());
        r.setUnidades(unidades);
        r.setTotalVendido(total.setScale(2, RoundingMode.HALF_UP));
        r.setDevoluciones(devoluciones == null ? null : devoluciones.setScale(2, RoundingMode.HALF_UP));
        r.setTotalNeto(neto.setScale(2, RoundingMode.HALF_UP));
        r.setOpGravada(opGravada);
        r.setIgv(neto.setScale(2, RoundingMode.HALF_UP).subtract(opGravada));
        r.setGananciaEstimada(ganancia.setScale(2, RoundingMode.HALF_UP));
        return r;
    }

    // ================================================================== exportación

    /**
     * CUS-06 paso 7: exporta a CSV para abrir en Excel.
     * Usa ";" como separador y UTF-8 con BOM para que Excel en español muestre bien las tildes.
     */
    public void exportarCSV(ResultadoReporte r, File archivo) throws Exception {
        if (r == null) {
            throw new NegocioException("Primero genere el reporte");
        }
        try (BufferedWriter w = Files.newBufferedWriter(archivo.toPath(), StandardCharsets.UTF_8)) {
            w.write('﻿');
            FiltroReporte f = r.getFiltro();
            w.write("Reporte de ventas FerreRed;Del " + f.getInicio().format(FECHA) + " al " + f.getFin().format(FECHA));
            w.newLine();
            w.newLine();
            w.write("Fecha;Comprobante;Cajero;Método de pago;Producto;Categoría;Cantidad;P. unitario;Subtotal;Ganancia estimada");
            w.newLine();
            for (FilaReporte fila : r.getFilas()) {
                w.write(String.join(";",
                        fila.getFecha().format(FECHA_HORA), csv(fila.getComprobante()), csv(fila.getCajero()),
                        csv(fila.getMetodoPago()), csv(fila.getProducto()), csv(fila.getCategoria()),
                        String.valueOf(fila.getCantidad()), fila.getPrecioUnitario().toPlainString(),
                        fila.getSubtotal().toPlainString(), fila.getGanancia().toPlainString()));
                w.newLine();
            }
            ResumenReporte s = r.getResumen();
            w.newLine();
            linea(w, "N.° de ventas", String.valueOf(s.getCantidadVentas()));
            linea(w, "Unidades vendidas", String.valueOf(s.getUnidades()));
            linea(w, "Total vendido", s.getTotalVendido().toPlainString());
            linea(w, "Devoluciones parciales", s.getDevoluciones() == null ? "No aplica (filtro por categoría)"
                    : s.getDevoluciones().toPlainString());
            linea(w, "Total neto", s.getTotalNeto().toPlainString());
            linea(w, "Op. gravada", s.getOpGravada().toPlainString());
            linea(w, "IGV 18%", s.getIgv().toPlainString());
            linea(w, "Ganancia estimada", s.getGananciaEstimada().toPlainString());
            w.newLine();
            w.write("Productos más vendidos;Unidades;Importe");
            w.newLine();
            for (ProductoVendido p : r.getMasVendidos()) {
                linea(w, csv(p.getProducto()), p.getCantidad() + ";" + p.getImporte().toPlainString());
            }
        }
    }

    private void linea(BufferedWriter w, String etiqueta, String valor) throws Exception {
        w.write(etiqueta + ";" + valor);
        w.newLine();
    }

    /** Escapa un texto para CSV: si tiene ; o comillas, lo encierra entre comillas. */
    String csv(String texto) {
        if (texto == null) {
            return "";
        }
        if (texto.contains(";") || texto.contains("\"") || texto.contains("\n")) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
    }
}
