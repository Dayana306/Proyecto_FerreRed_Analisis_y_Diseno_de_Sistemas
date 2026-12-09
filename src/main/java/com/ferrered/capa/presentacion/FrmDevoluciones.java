package com.ferrered.capa.presentacion;

import com.ferrered.capa.datos.entidades.Cliente;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.Devolucion;
import com.ferrered.capa.datos.entidades.Venta;
import com.ferrered.capa.negocio.DevolucionController;
import com.ferrered.capa.negocio.util.NegocioException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * CUS-07 Procesar devolución o anulación. Responsable: Módulo B - Ventas y Devoluciones.
 *
 * Flujo:
 *  1. Buscar la venta por su comprobante (ej. B001-00000001).
 *  2. Elegir "Anulación total" o "Devolución parcial" (en parcial se escribe cuántas
 *     unidades de cada producto se devuelven, en la última columna).
 *  3. Escribir el motivo y procesar.
 * Cada venta admite una sola operación de devolución o anulación.
 */
public class FrmDevoluciones extends FrmBase {

    private static final int COL_DEVOLVER = 4;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final DevolucionController controller = new DevolucionController();
    private Venta venta;                 // null = ninguna venta cargada
    private boolean cargando = false;    // evita recalcular mientras se llena la tabla

    // ---- búsqueda ----
    private final JTextField txtComprobante = new JTextField(16);
    private final JButton btnBuscar = new JButton("Buscar");

    // ---- datos de la venta ----
    private final JLabel lblCliente = new JLabel("-");
    private final JLabel lblFecha = new JLabel("-");
    private final JLabel lblTotal = new JLabel("-");
    private final JLabel lblEstado = new JLabel("-");

    // ---- detalle ----
    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Código", "Producto", "Cant. vendida", "P. Unit. (S/)", "Cant. a devolver"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return column == COL_DEVOLVER && rbParcial.isSelected();
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == COL_DEVOLVER || column == 2 ? Integer.class : Object.class;
        }
    };
    private final JTable tabla = new JTable(modelo);

    // ---- operación ----
    private final JRadioButton rbTotal = new JRadioButton("Anulación total", true);
    private final JRadioButton rbParcial = new JRadioButton("Devolución parcial");
    private final JTextField txtMotivo = new JTextField(40);
    private final JLabel lblMonto = new JLabel("0.00");
    private final JButton btnProcesar = new JButton("Procesar");
    private final JButton btnLimpiar = new JButton("Limpiar");

    public FrmDevoluciones() {
        super("Devoluciones y Anulaciones");
        setSize(1050, 640);
        setLocationRelativeTo(null);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));
        centro.add(crearPanelSuperior(), BorderLayout.NORTH);
        centro.add(crearPanelTabla(), BorderLayout.CENTER);
        centro.add(crearPanelOperacion(), BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);

        registrarEventos();
        limpiar();
    }

    // ================================================================== armado de la vista

    private JPanel crearPanelSuperior() {
        JPanel busqueda = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        busqueda.add(etiqueta("N.° de comprobante (ej. B001-00000001):", 'N', txtComprobante));
        busqueda.add(txtComprobante);
        busqueda.add(btnBuscar);

        JPanel datos = new JPanel(new GridLayout(1, 4, 12, 0));
        datos.setBorder(BorderFactory.createTitledBorder("Datos de la venta"));
        datos.add(dato("Cliente:", lblCliente));
        datos.add(dato("Fecha:", lblFecha));
        datos.add(dato("Total (S/):", lblTotal));
        datos.add(dato("Estado:", lblEstado));

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.add(busqueda, BorderLayout.NORTH);
        p.add(datos, BorderLayout.CENTER);
        return p;
    }

    private JPanel dato(String titulo, JLabel valor) {
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JLabel(titulo), BorderLayout.NORTH);
        valor.setFont(valor.getFont().deriveFont(Font.BOLD));
        p.add(valor, BorderLayout.CENTER);
        return p;
    }

    private JScrollPane crearPanelTabla() {
        tabla.setRowHeight(28);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(320);
        tabla.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        return new JScrollPane(tabla);
    }

    private JPanel crearPanelOperacion() {
        ButtonGroup grupo = new ButtonGroup();
        grupo.add(rbTotal);
        grupo.add(rbParcial);
        rbTotal.setMnemonic('T');
        rbParcial.setMnemonic('P');

        JPanel tipo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tipo.add(new JLabel("Operación:"));
        tipo.add(rbTotal);
        tipo.add(rbParcial);
        tipo.add(new JLabel("   (en parcial, escriba las unidades en \"Cant. a devolver\")"));

        JPanel motivo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        motivo.add(etiqueta("Motivo *:", 'M', txtMotivo));
        motivo.add(txtMotivo);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JLabel lblTxtMonto = new JLabel("Monto a devolver (S/):");
        lblTxtMonto.setFont(lblTxtMonto.getFont().deriveFont(Font.BOLD, 16f));
        lblMonto.setFont(lblMonto.getFont().deriveFont(Font.BOLD, 22f));
        acciones.add(lblTxtMonto);
        acciones.add(lblMonto);
        btnProcesar.setFont(btnProcesar.getFont().deriveFont(Font.BOLD));
        btnProcesar.setPreferredSize(new Dimension(150, 40));
        acciones.add(btnLimpiar);
        acciones.add(btnProcesar);

        JPanel p = new JPanel(new GridLayout(3, 1, 0, 6));
        p.add(tipo);
        p.add(motivo);
        p.add(acciones);
        return p;
    }

    /** Etiqueta con atajo de teclado Alt+letra (accesibilidad, RSU). */
    private JLabel etiqueta(String texto, char atajo, JComponent campo) {
        JLabel l = new JLabel(texto);
        l.setDisplayedMnemonic(atajo);
        l.setLabelFor(campo);
        return l;
    }

    private void registrarEventos() {
        txtComprobante.addActionListener(e -> buscar());
        btnBuscar.addActionListener(e -> buscar());
        rbTotal.addActionListener(e -> cambiarModo());
        rbParcial.addActionListener(e -> cambiarModo());
        modelo.addTableModelListener(e -> {
            if (!cargando) {
                actualizarMonto();
            }
        });
        btnProcesar.addActionListener(e -> procesar());
        btnLimpiar.addActionListener(e -> limpiar());
    }

    // ================================================================== acciones

    private void buscar() {
        try {
            Venta v = controller.buscarVenta(txtComprobante.getText());
            Cliente c = controller.obtenerCliente(v);
            venta = v;
            lblCliente.setText(c == null ? "-" : c.toString());
            lblFecha.setText(v.getFecha().format(FECHA));
            lblTotal.setText(v.getTotal().toPlainString());
            lblEstado.setText(v.getEstado());
            rbTotal.setSelected(true);
            cambiarModo();
            txtMotivo.requestFocus();
        } catch (NegocioException ex) {
            limpiar();
            error(ex.getMessage());                     // A1: no existe, ya anulada, ya devuelta
        } catch (Exception ex) {
            limpiar();
            error("Error al buscar la venta:\n" + ex.getMessage());
        }
    }

    /** Total: se devuelve todo (columna bloqueada). Parcial: el usuario escribe las cantidades. */
    private void cambiarModo() {
        if (tabla.isEditing()) {
            tabla.getCellEditor().cancelCellEditing();
        }
        cargando = true;
        modelo.setRowCount(0);
        if (venta != null) {
            for (DetalleVenta d : venta.getDetalles()) {
                modelo.addRow(new Object[]{
                        d.getCodigoBarras(), d.getNombreProducto(), d.getCantidad(), d.getPrecioUnitario(),
                        rbTotal.isSelected() ? d.getCantidad() : 0
                });
            }
        }
        cargando = false;
        actualizarMonto();
    }

    private List<Integer> leerCantidades() {
        List<Integer> lista = new ArrayList<>();
        for (int i = 0; i < modelo.getRowCount(); i++) {
            Object valor = modelo.getValueAt(i, COL_DEVOLVER);
            lista.add(valor instanceof Integer n ? n : 0);
        }
        return lista;
    }

    private void actualizarMonto() {
        BigDecimal monto = (venta == null) ? BigDecimal.ZERO.setScale(2)
                : controller.montoPrevio(venta, rbTotal.isSelected(), leerCantidades());
        lblMonto.setText(monto.toPlainString());
    }

    private void procesar() {
        if (venta == null) {
            error("Primero busque una venta por su número de comprobante");
            return;
        }
        if (tabla.isEditing()) {
            tabla.getCellEditor().stopCellEditing();
        }
        boolean total = rbTotal.isSelected();
        String operacion = total ? "ANULAR la venta completa" : "registrar la DEVOLUCIÓN PARCIAL";
        if (!confirmar("¿Desea " + operacion + "?\n\nMonto a devolver: S/ " + lblMonto.getText()
                + "\nLos productos devueltos volverán al inventario.\nEsta operación no se puede deshacer.")) {
            return;
        }
        try {
            Devolucion d = controller.procesar(venta, total, leerCantidades(), txtMotivo.getText());
            info("Operación registrada correctamente\n\nEstado de la venta: " + venta.getEstado()
                    + "\nMonto devuelto: S/ " + d.getMonto());
            limpiar();
        } catch (NegocioException ex) {
            error(ex.getMessage());                     // A2: cantidad mayor a la vendida, sin motivo...
        } catch (Exception ex) {
            error("No se pudo procesar. No se guardó ningún cambio.\n" + ex.getMessage());
        }
    }

    private void limpiar() {
        venta = null;
        txtComprobante.setText("");
        txtMotivo.setText("");
        lblCliente.setText("-");
        lblFecha.setText("-");
        lblTotal.setText("-");
        lblEstado.setText("-");
        rbTotal.setSelected(true);
        cambiarModo();
        txtComprobante.requestFocus();
    }
}
