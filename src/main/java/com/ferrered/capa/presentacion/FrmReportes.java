package com.ferrered.capa.presentacion;

import com.ferrered.capa.datos.dto.FilaReporte;
import com.ferrered.capa.datos.dto.FiltroReporte;
import com.ferrered.capa.datos.dto.ProductoVendido;
import com.ferrered.capa.datos.dto.ResultadoReporte;
import com.ferrered.capa.datos.dto.ResumenReporte;
import com.ferrered.capa.datos.entidades.Categoria;
import com.ferrered.capa.datos.entidades.MetodoPago;
import com.ferrered.capa.datos.entidades.Usuario;
import com.ferrered.capa.negocio.ReporteController;
import com.ferrered.capa.negocio.util.NegocioException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SpinnerDateModel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/**
 * CUS-06 Generar reporte de ventas. Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * Filtros: rango de fechas (obligatorio), cajero, método de pago y categoría.
 * Muestra el detalle de lo vendido, los totales y los productos más vendidos.
 * Exportar: CSV (se abre en Excel) e Imprimir (elegir "Microsoft Print to PDF" para obtener un PDF).
 * Las ventas anuladas no se incluyen.
 */
public class FrmReportes extends FrmBase {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ReporteController controller = new ReporteController();
    private ResultadoReporte resultado;

    // ---- filtros ----
    private final JSpinner spnInicio = crearSpinnerFecha();
    private final JSpinner spnFin = crearSpinnerFecha();
    private final JComboBox<Usuario> cboCajero = new JComboBox<>();
    private final JComboBox<MetodoPago> cboMetodo = new JComboBox<>();
    private final JComboBox<Categoria> cboCategoria = new JComboBox<>();
    private final JButton btnGenerar = new JButton("Generar reporte");

    // ---- tablas ----
    private final DefaultTableModel modeloDetalle = modeloNoEditable(
            "Fecha", "Comprobante", "Cajero", "Método", "Producto", "Categoría", "Cant.", "P. Unit.", "Subtotal", "Ganancia");
    private final JTable tablaDetalle = new JTable(modeloDetalle);
    private final DefaultTableModel modeloTop = modeloNoEditable("N.°", "Producto", "Unidades", "Importe (S/)");
    private final JTable tablaTop = new JTable(modeloTop);

    // ---- resumen ----
    private final JLabel lblVentas = valor();
    private final JLabel lblUnidades = valor();
    private final JLabel lblTotal = valor();
    private final JLabel lblDevoluciones = valor();
    private final JLabel lblNeto = valor();
    private final JLabel lblGravada = valor();
    private final JLabel lblIgv = valor();
    private final JLabel lblGanancia = valor();

    private final JButton btnCsv = new JButton("Exportar a Excel (CSV)");
    private final JButton btnImprimir = new JButton("Imprimir / PDF");

    public FrmReportes() {
        super("Reportes de Ventas");
        setSize(1250, 720);
        setLocationRelativeTo(null);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));
        centro.add(crearPanelFiltros(), BorderLayout.NORTH);

        JTabbedPane pestanas = new JTabbedPane();
        tablaDetalle.setRowHeight(24);
        tablaDetalle.getColumnModel().getColumn(4).setPreferredWidth(220);
        tablaTop.setRowHeight(24);
        tablaTop.getColumnModel().getColumn(1).setPreferredWidth(320);
        pestanas.addTab("Detalle de ventas", new JScrollPane(tablaDetalle));
        pestanas.addTab("Productos más vendidos", new JScrollPane(tablaTop));
        centro.add(pestanas, BorderLayout.CENTER);
        centro.add(crearPanelResumen(), BorderLayout.EAST);
        add(centro, BorderLayout.CENTER);

        valoresIniciales();
        btnGenerar.addActionListener(e -> generar());
        btnCsv.addActionListener(e -> exportarCsv());
        btnImprimir.addActionListener(e -> imprimir());
        btnCsv.setEnabled(false);
        btnImprimir.setEnabled(false);
        getRootPane().setDefaultButton(btnGenerar);    // Enter = generar reporte
    }

    // ================================================================== armado de la vista

    private static JSpinner crearSpinnerFecha() {
        JSpinner s = new JSpinner(new SpinnerDateModel());
        s.setEditor(new JSpinner.DateEditor(s, "dd/MM/yyyy"));
        s.setPreferredSize(new Dimension(120, 30));
        return s;
    }

    private static DefaultTableModel modeloNoEditable(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static JLabel valor() {
        JLabel l = new JLabel("-", SwingConstants.RIGHT);
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        return l;
    }

    /**
     * Dos filas: fechas + botón arriba, filtros opcionales abajo. Con WrapLayout, si la
     * pantalla es angosta los controles bajan de línea pero siguen visibles.
     */
    private JPanel crearPanelFiltros() {
        JPanel fila1 = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        fila1.add(etiqueta("Desde *:", 'D', spnInicio));
        fila1.add(spnInicio);
        fila1.add(etiqueta("Hasta *:", 'H', spnFin));
        fila1.add(spnFin);
        btnGenerar.setFont(btnGenerar.getFont().deriveFont(Font.BOLD));
        fila1.add(btnGenerar);

        cboCajero.setPreferredSize(new Dimension(230, 30));
        cboMetodo.setPreferredSize(new Dimension(160, 30));
        cboCategoria.setPreferredSize(new Dimension(170, 30));
        JPanel fila2 = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        fila2.add(etiqueta("Cajero:", 'J', cboCajero));
        fila2.add(cboCajero);
        fila2.add(etiqueta("Método de pago:", 'M', cboMetodo));
        fila2.add(cboMetodo);
        fila2.add(etiqueta("Categoría:", 'C', cboCategoria));
        fila2.add(cboCategoria);

        JPanel p = new JPanel(new BorderLayout());
        p.add(fila1, BorderLayout.NORTH);
        p.add(fila2, BorderLayout.SOUTH);
        return p;
    }

    private JPanel crearPanelResumen() {
        JPanel datos = new JPanel(new GridLayout(0, 2, 8, 8));
        datos.add(new JLabel("N.° de ventas:"));
        datos.add(lblVentas);
        datos.add(new JLabel("Unidades vendidas:"));
        datos.add(lblUnidades);
        datos.add(new JLabel("Total vendido (S/):"));
        datos.add(lblTotal);
        datos.add(new JLabel("Devoluciones (S/):"));
        datos.add(lblDevoluciones);
        JLabel txtNeto = new JLabel("TOTAL NETO (S/):");
        txtNeto.setFont(txtNeto.getFont().deriveFont(Font.BOLD, 15f));
        lblNeto.setFont(lblNeto.getFont().deriveFont(Font.BOLD, 18f));
        datos.add(txtNeto);
        datos.add(lblNeto);
        datos.add(new JLabel("Op. gravada (S/):"));
        datos.add(lblGravada);
        datos.add(new JLabel("IGV 18% (S/):"));
        datos.add(lblIgv);
        datos.add(new JLabel("Ganancia estimada (S/):"));
        datos.add(lblGanancia);

        JPanel botones = new JPanel(new GridLayout(2, 1, 0, 8));
        botones.add(btnCsv);
        botones.add(btnImprimir);

        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder("Resumen"),
                BorderFactory.createEmptyBorder(6, 8, 8, 8)));
        p.setPreferredSize(new Dimension(320, 0));
        p.add(datos, BorderLayout.NORTH);
        p.add(botones, BorderLayout.SOUTH);
        p.add(new JLabel("<html><small>No incluye ventas anuladas. Total neto = total vendido menos "
                + "devoluciones parciales. La ganancia usa el precio de compra actual de cada producto."
                + "</small></html>"), BorderLayout.CENTER);
        return p;
    }

    private JLabel etiqueta(String texto, char atajo, JComponent campo) {
        JLabel l = new JLabel(texto);
        l.setDisplayedMnemonic(atajo);
        l.setLabelFor(campo);
        return l;
    }

    // ================================================================== carga inicial

    /** Rango por defecto: del primer día del mes hasta hoy. Combos con la opción "Todos". */
    private void valoresIniciales() {
        LocalDate hoy = LocalDate.now();
        spnInicio.setValue(aDate(hoy.withDayOfMonth(1)));
        spnFin.setValue(aDate(hoy));

        Usuario todos = new Usuario();
        todos.setNombres("Todos");
        todos.setApellidos("");
        cboCajero.addItem(todos);
        MetodoPago todosMetodos = new MetodoPago();
        todosMetodos.setNombre("Todos");
        cboMetodo.addItem(todosMetodos);
        Categoria todas = new Categoria();
        todas.setNombre("Todas");
        cboCategoria.addItem(todas);
        try {
            for (Usuario u : controller.listarUsuarios()) {
                cboCajero.addItem(u);
            }
            for (MetodoPago m : controller.listarMetodosPago()) {
                cboMetodo.addItem(m);
            }
            for (Categoria c : controller.listarCategorias()) {
                cboCategoria.addItem(c);
            }
        } catch (Exception ex) {
            error("No se pudieron cargar los filtros:\n" + ex.getMessage());
        }
    }

    private static Date aDate(LocalDate d) {
        return Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static LocalDate aLocalDate(Object valor) {
        return ((Date) valor).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    // ================================================================== acciones

    private void generar() {
        FiltroReporte f = new FiltroReporte();
        f.setInicio(aLocalDate(spnInicio.getValue()));
        f.setFin(aLocalDate(spnFin.getValue()));
        f.setIdUsuario(((Usuario) cboCajero.getSelectedItem()).getIdUsuario());
        f.setIdMetodoPago(((MetodoPago) cboMetodo.getSelectedItem()).getIdMetodoPago());
        f.setIdCategoria(((Categoria) cboCategoria.getSelectedItem()).getIdCategoria());
        try {
            resultado = controller.generar(f);
            mostrar(resultado);
        } catch (NegocioException ex) {
            limpiar();
            info(ex.getMessage());                  // A1 sin ventas / A2 fechas inválidas
        } catch (Exception ex) {
            limpiar();
            error("No se pudo generar el reporte:\n" + ex.getMessage());
        }
    }

    private void mostrar(ResultadoReporte r) {
        modeloDetalle.setRowCount(0);
        for (FilaReporte f : r.getFilas()) {
            modeloDetalle.addRow(new Object[]{
                f.getFecha().format(FECHA_HORA), f.getComprobante(), f.getCajero(), f.getMetodoPago(),
                f.getProducto(), f.getCategoria(), f.getCantidad(), f.getPrecioUnitario(), f.getSubtotal(), f.getGanancia()
            });
        }
        modeloTop.setRowCount(0);
        int n = 1;
        for (ProductoVendido p : r.getMasVendidos()) {
            modeloTop.addRow(new Object[]{n++, p.getProducto(), p.getCantidad(), p.getImporte()});
        }
        ResumenReporte s = r.getResumen();
        lblVentas.setText(String.valueOf(s.getCantidadVentas()));
        lblUnidades.setText(String.valueOf(s.getUnidades()));
        lblTotal.setText(s.getTotalVendido().toPlainString());
        lblDevoluciones.setText(s.getDevoluciones() == null ? "No aplica*" : "- " + s.getDevoluciones().toPlainString());
        lblDevoluciones.setToolTipText(s.getDevoluciones() == null
                ? "Con filtro de categoría no se descuentan devoluciones parciales" : null);
        lblNeto.setText(s.getTotalNeto().toPlainString());
        lblGravada.setText(s.getOpGravada().toPlainString());
        lblIgv.setText(s.getIgv().toPlainString());
        lblGanancia.setText(s.getGananciaEstimada().toPlainString());
        btnCsv.setEnabled(true);
        btnImprimir.setEnabled(true);
    }

    private void limpiar() {
        resultado = null;
        modeloDetalle.setRowCount(0);
        modeloTop.setRowCount(0);
        for (JLabel l : new JLabel[]{lblVentas, lblUnidades, lblTotal, lblDevoluciones, lblNeto, lblGravada, lblIgv, lblGanancia}) {
            l.setText("-");
        }
        btnCsv.setEnabled(false);
        btnImprimir.setEnabled(false);
    }

    private void exportarCsv() {
        FiltroReporte f = resultado.getFiltro();
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Archivo CSV (Excel)", "csv"));
        chooser.setSelectedFile(new File("reporte_ventas_" + f.getInicio() + "_al_" + f.getFin() + ".csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File archivo = chooser.getSelectedFile();
        if (!archivo.getName().toLowerCase().endsWith(".csv")) {
            archivo = new File(archivo.getParentFile(), archivo.getName() + ".csv");
        }
        try {
            controller.exportarCSV(resultado, archivo);
            info("Reporte exportado en:\n" + archivo.getAbsolutePath());
        } catch (Exception ex) {
            error("No se pudo exportar el reporte:\n" + ex.getMessage());
        }
    }

    /** Imprime el detalle. Para un PDF, elegir la impresora "Microsoft Print to PDF". */
    private void imprimir() {
        FiltroReporte f = resultado.getFiltro();
        ResumenReporte s = resultado.getResumen();
        MessageFormat encabezado = new MessageFormat("FerreRed - Ventas del " + f.getInicio().format(FECHA)
                + " al " + f.getFin().format(FECHA));
        MessageFormat pie = new MessageFormat("Total neto S/ " + s.getTotalNeto().toPlainString().replace("'", "")
                + "  |  " + s.getCantidadVentas() + " ventas  |  Página {0}");
        try {
            tablaDetalle.print(JTable.PrintMode.FIT_WIDTH, encabezado, pie);
        } catch (Exception ex) {
            error("No se pudo imprimir:\n" + ex.getMessage());
        }
    }
}
