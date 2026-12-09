package com.ferrered.capa.presentacion;

import com.ferrered.capa.datos.entidades.Cliente;
import com.ferrered.capa.datos.entidades.Comprobante;
import com.ferrered.capa.datos.entidades.DetalleVenta;
import com.ferrered.capa.datos.entidades.MetodoPago;
import com.ferrered.capa.datos.entidades.Venta;
import com.ferrered.capa.negocio.ClienteController;
import com.ferrered.capa.negocio.VentaController;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Validador;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * CUS-04 Registrar venta. Responsable: Módulo B - Ventas y Devoluciones.
 *
 * Flujo del cajero:
 *  1. (Opcional) Ingresa DNI/RUC del cliente; por defecto es "Cliente Varios".
 *  2. Escanea cada producto: el lector USB escribe el código y presiona Enter.
 *  3. Elige comprobante y método de pago; si es efectivo, ingresa el monto recibido.
 *  4. Confirma la venta (botón o F12).
 *
 * Atajos: F2 = código de barras, F4 = monto recibido, Supr = quitar producto, F12 = confirmar.
 * Solo se comunica con VentaController y ClienteController (patrón MVC / Capas).
 */
public class FrmVentas extends FrmBase {

    private final VentaController ventaCtrl = new VentaController();
    private final ClienteController clienteCtrl = new ClienteController();

    private Venta venta;
    private Cliente cliente;

    // ---- cliente ----
    private final JLabel lblCliente = new JLabel();
    private final JTextField txtDocumento = new JTextField(12);
    private final JButton btnBuscarCliente = new JButton("Buscar");
    private final JButton btnClienteVarios = new JButton("Cliente Varios");

    // ---- producto ----
    private final JTextField txtCodigo = new JTextField(18);
    private final JSpinner spnCantidad = new JSpinner(new SpinnerNumberModel(1, 1, 9999, 1));
    private final JButton btnAgregar = new JButton("Agregar");

    // ---- carrito ----
    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Código", "Producto", "Cant.", "P. Unit. (S/)", "Subtotal (S/)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final JButton btnQuitar = new JButton("Quitar producto (Supr)");

    // ---- resumen y pago ----
    private final JComboBox<String> cboComprobante =
            new JComboBox<>(new String[]{VentaController.BOLETA, VentaController.FACTURA});
    private final JLabel lblNumero = new JLabel("-");
    private final JComboBox<MetodoPago> cboMetodoPago = new JComboBox<>();
    private final JLabel lblSubtotal = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel lblIgv = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel lblTotal = new JLabel("0.00", SwingConstants.RIGHT);
    private final JTextField txtRecibido = new JTextField(8);
    private final JLabel lblVuelto = new JLabel("0.00", SwingConstants.RIGHT);
    private final JButton btnConfirmar = new JButton("Confirmar venta (F12)");
    private final JButton btnCancelar = new JButton("Cancelar venta");

    public FrmVentas() {
        super("Registrar Venta");
        setSize(1200, 700);
        setLocationRelativeTo(null);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));

        JPanel arriba = new JPanel(new GridLayout(2, 1, 0, 6));
        arriba.add(crearPanelCliente());
        arriba.add(crearPanelProducto());
        centro.add(arriba, BorderLayout.NORTH);
        centro.add(crearPanelCarrito(), BorderLayout.CENTER);
        centro.add(crearPanelResumen(), BorderLayout.EAST);
        add(centro, BorderLayout.CENTER);

        cargarMetodosPago();
        registrarEventos();
        registrarAtajos();
        nuevaVenta();
    }

    // ================================================================== armado de la vista

    private JPanel crearPanelCliente() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.add(new JLabel("Cliente:"));
        lblCliente.setFont(lblCliente.getFont().deriveFont(Font.BOLD));
        lblCliente.setPreferredSize(new Dimension(320, 26));
        p.add(lblCliente);
        p.add(etiqueta("DNI / RUC:", 'D', txtDocumento));
        p.add(txtDocumento);
        p.add(btnBuscarCliente);
        p.add(btnClienteVarios);
        return p;
    }

    private JPanel crearPanelProducto() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        txtCodigo.setFont(txtCodigo.getFont().deriveFont(20f));
        p.add(etiqueta("Código de barras (F2):", 'C', txtCodigo));
        p.add(txtCodigo);
        p.add(etiqueta("Cantidad:", 'N', spnCantidad));
        spnCantidad.setPreferredSize(new Dimension(80, 30));
        p.add(spnCantidad);
        p.add(btnAgregar);
        return p;
    }

    private JPanel crearPanelCarrito() {
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(28);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(320);

        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        abajo.add(btnQuitar);
        p.add(abajo, BorderLayout.SOUTH);
        return p;
    }

    private JPanel crearPanelResumen() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Resumen y pago"));
        p.setPreferredSize(new Dimension(340, 0));

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 8, 6, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        int fila = 0;
        fila = agregar(p, c, fila, etiqueta("Comprobante:", 'B', cboComprobante), cboComprobante);
        fila = agregar(p, c, fila, new JLabel("N.° a emitir:"), lblNumero);
        fila = agregar(p, c, fila, etiqueta("Método de pago:", 'M', cboMetodoPago), cboMetodoPago);
        fila = agregar(p, c, fila, new JLabel("Op. gravada (S/):"), lblSubtotal);
        fila = agregar(p, c, fila, new JLabel("IGV 18% (S/):"), lblIgv);

        JLabel lblTxtTotal = new JLabel("TOTAL (S/):");
        Font grande = lblTotal.getFont().deriveFont(Font.BOLD, 26f);
        lblTxtTotal.setFont(grande.deriveFont(20f));
        lblTotal.setFont(grande);
        fila = agregar(p, c, fila, lblTxtTotal, lblTotal);

        fila = agregar(p, c, fila, etiqueta("Recibido (F4):", 'R', txtRecibido), txtRecibido);
        lblVuelto.setFont(lblVuelto.getFont().deriveFont(Font.BOLD, 18f));
        fila = agregar(p, c, fila, new JLabel("Vuelto (S/):"), lblVuelto);

        c.gridx = 0; c.gridy = fila++; c.gridwidth = 2;
        c.insets = new Insets(18, 8, 6, 8);
        btnConfirmar.setFont(btnConfirmar.getFont().deriveFont(Font.BOLD, 16f));
        btnConfirmar.setPreferredSize(new Dimension(0, 48));
        p.add(btnConfirmar, c);
        c.gridy = fila++;
        c.insets = new Insets(6, 8, 6, 8);
        p.add(btnCancelar, c);

        c.gridy = fila;
        c.weighty = 1;
        p.add(new JLabel(" "), c);           // empuja todo hacia arriba
        return p;
    }

    private int agregar(JPanel p, GridBagConstraints c, int fila, JLabel lbl, JComponent comp) {
        c.gridwidth = 1;
        c.gridx = 0; c.gridy = fila; c.weightx = 0;
        p.add(lbl, c);
        c.gridx = 1; c.weightx = 1;
        p.add(comp, c);
        return fila + 1;
    }

    /** Etiqueta con atajo de teclado Alt+letra (accesibilidad, RSU). */
    private JLabel etiqueta(String texto, char atajo, JComponent campo) {
        JLabel l = new JLabel(texto);
        l.setDisplayedMnemonic(atajo);
        l.setLabelFor(campo);
        return l;
    }

    // ================================================================== eventos

    private void registrarEventos() {
        txtCodigo.addActionListener(e -> agregarProducto());      // Enter del lector USB
        btnAgregar.addActionListener(e -> agregarProducto());
        btnQuitar.addActionListener(e -> quitarProducto());
        txtDocumento.addActionListener(e -> buscarCliente());
        btnBuscarCliente.addActionListener(e -> buscarCliente());
        btnClienteVarios.addActionListener(e -> usarClienteVarios());
        cboComprobante.addActionListener(e -> mostrarNumeroComprobante());
        cboMetodoPago.addActionListener(e -> actualizarPago());
        txtRecibido.addActionListener(e -> confirmarVenta());
        txtRecibido.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { calcularVuelto(); }
            @Override public void removeUpdate(DocumentEvent e) { calcularVuelto(); }
            @Override public void changedUpdate(DocumentEvent e) { calcularVuelto(); }
        });
        btnConfirmar.addActionListener(e -> confirmarVenta());
        btnCancelar.addActionListener(e -> cancelarVenta());
    }

    private void registrarAtajos() {
        atajo(KeyEvent.VK_F2, "codigo", () -> txtCodigo.requestFocus());
        atajo(KeyEvent.VK_F4, "recibido", () -> txtRecibido.requestFocus());
        atajo(KeyEvent.VK_F12, "confirmar", this::confirmarVenta);
        tabla.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "quitar");
        tabla.getActionMap().put("quitar", accion(this::quitarProducto));
    }

    private void atajo(int tecla, String nombre, Runnable r) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(tecla, 0), nombre);
        getRootPane().getActionMap().put(nombre, accion(r));
    }

    private AbstractAction accion(Runnable r) {
        return new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        };
    }

    // ================================================================== carga inicial

    private void cargarMetodosPago() {
        try {
            for (MetodoPago m : ventaCtrl.listarMetodosPago()) {
                cboMetodoPago.addItem(m);
            }
        } catch (Exception ex) {
            error("No se pudieron cargar los métodos de pago:\n" + ex.getMessage());
        }
    }

    /** Deja la pantalla lista para la siguiente venta. */
    private void nuevaVenta() {
        venta = ventaCtrl.nuevaVenta();
        usarClienteVarios();
        cboComprobante.setSelectedItem(VentaController.BOLETA);
        if (cboMetodoPago.getItemCount() > 0) {
            cboMetodoPago.setSelectedIndex(0);
        }
        txtRecibido.setText("");
        spnCantidad.setValue(1);
        txtCodigo.setText("");
        refrescarCarrito();
        mostrarNumeroComprobante();
        actualizarPago();
        txtCodigo.requestFocusInWindow();
    }

    // ================================================================== cliente

    private void usarClienteVarios() {
        try {
            cliente = clienteCtrl.obtenerClienteVarios();
            lblCliente.setText(cliente.toString());
            txtDocumento.setText("");
        } catch (Exception ex) {
            error(ex.getMessage());
        }
    }

    private void buscarCliente() {
        String doc = txtDocumento.getText().trim();
        try {
            Cliente encontrado = clienteCtrl.buscarPorDocumento(doc);
            if (encontrado == null) {
                if (confirmar("No existe un cliente con el documento " + doc + ".\n¿Desea registrarlo?")) {
                    encontrado = registrarClienteRapido(doc);
                }
                if (encontrado == null) {
                    return;
                }
            }
            cliente = encontrado;
            lblCliente.setText(cliente + "  (" + cliente.getDniRuc() + ")");
            txtCodigo.requestFocus();
        } catch (NegocioException ex) {
            error(ex.getMessage());
        } catch (Exception ex) {
            error("Error al buscar el cliente:\n" + ex.getMessage());
        }
    }

    /** Pequeño formulario: DNI pide nombres y apellidos; RUC pide razón social. */
    private Cliente registrarClienteRapido(String doc) throws Exception {
        boolean esRuc = Validador.esRuc(doc);
        JTextField txtNombres = new JTextField(22);
        JTextField txtApellidos = new JTextField(22);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel(esRuc ? "Razón social:" : "Nombres:"));
        form.add(txtNombres);
        if (!esRuc) {
            form.add(new JLabel("Apellidos:"));
            form.add(txtApellidos);
        }
        int op = javax.swing.JOptionPane.showConfirmDialog(this, form, "Nuevo cliente - " + doc,
                javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (op != javax.swing.JOptionPane.OK_OPTION) {
            return null;
        }
        Cliente c = clienteCtrl.registrarRapido(doc, txtNombres.getText(), txtApellidos.getText());
        info("Cliente registrado correctamente");
        return c;
    }

    // ================================================================== carrito

    private void agregarProducto() {
        try {
            ventaCtrl.agregarProducto(venta, txtCodigo.getText(), (Integer) spnCantidad.getValue());
            refrescarCarrito();
        } catch (NegocioException ex) {
            error(ex.getMessage());                     // A1: stock insuficiente, código inexistente...
        } catch (Exception ex) {
            error("Error al agregar el producto:\n" + ex.getMessage());
        } finally {
            txtCodigo.setText("");
            spnCantidad.setValue(1);
            txtCodigo.requestFocus();                   // listo para el siguiente escaneo
        }
    }

    private void quitarProducto() {
        try {
            ventaCtrl.quitarProducto(venta, tabla.getSelectedRow());
            refrescarCarrito();
        } catch (NegocioException ex) {
            error(ex.getMessage());
        }
        txtCodigo.requestFocus();
    }

    private void refrescarCarrito() {
        modelo.setRowCount(0);
        for (DetalleVenta d : venta.getDetalles()) {
            modelo.addRow(new Object[]{
                    d.getCodigoBarras(), d.getNombreProducto(), d.getCantidad(),
                    d.getPrecioUnitario(), d.getSubtotal()
            });
        }
        if (!venta.getDetalles().isEmpty()) {
            int ultima = venta.getDetalles().size() - 1;
            tabla.scrollRectToVisible(tabla.getCellRect(ultima, 0, true));
        }
        lblSubtotal.setText(venta.getSubtotal().toPlainString());
        lblIgv.setText(venta.getImpuesto().toPlainString());
        lblTotal.setText(venta.getTotal().toPlainString());
        calcularVuelto();
    }

    // ================================================================== pago

    private void mostrarNumeroComprobante() {
        try {
            lblNumero.setText(ventaCtrl.siguienteComprobante((String) cboComprobante.getSelectedItem()));
        } catch (Exception ex) {
            lblNumero.setText("-");
        }
    }

    /** El monto recibido y el vuelto solo aplican al pago en efectivo. */
    private void actualizarPago() {
        boolean efectivo = ventaCtrl.esEfectivo((MetodoPago) cboMetodoPago.getSelectedItem());
        txtRecibido.setEnabled(efectivo);
        if (!efectivo) {
            txtRecibido.setText("");
        }
        calcularVuelto();
    }

    private void calcularVuelto() {
        String texto = txtRecibido.getText().trim().replace(',', '.');
        try {
            BigDecimal recibido = new BigDecimal(texto);
            BigDecimal vuelto = recibido.subtract(venta.getTotal());
            lblVuelto.setText(vuelto.signum() >= 0 ? vuelto.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    : "Falta " + vuelto.negate().setScale(2, RoundingMode.HALF_UP));
        } catch (Exception ex) {
            lblVuelto.setText("0.00");
        }
    }

    // ================================================================== confirmar / cancelar

    private void confirmarVenta() {
        MetodoPago metodo = (MetodoPago) cboMetodoPago.getSelectedItem();
        String tipo = (String) cboComprobante.getSelectedItem();
        try {
            BigDecimal recibido = null;
            if (ventaCtrl.esEfectivo(metodo)) {
                recibido = Validador.aDecimal(txtRecibido.getText(), "Recibido");
            }
            Comprobante c = ventaCtrl.confirmarVenta(venta, cliente, metodo, tipo, recibido);

            String vuelto = (recibido == null) ? "" : "\nVuelto: S/ " + recibido.subtract(venta.getTotal());
            info("Venta registrada correctamente\n\n" + c.getTipo() + ": " + c.getSerie() + "-" + c.getNumero()
                    + "\nTotal: S/ " + venta.getTotal() + vuelto);
            nuevaVenta();
        } catch (NegocioException ex) {
            error(ex.getMessage());                     // A2: pago insuficiente, factura sin RUC...
        } catch (Exception ex) {
            error("No se pudo registrar la venta. No se guardó ningún cambio.\n" + ex.getMessage());
        }
    }

    private void cancelarVenta() {
        if (venta.getDetalles().isEmpty() || confirmar("¿Cancelar la venta actual?\nSe quitarán todos los productos.")) {
            nuevaVenta();
        }
    }
}
