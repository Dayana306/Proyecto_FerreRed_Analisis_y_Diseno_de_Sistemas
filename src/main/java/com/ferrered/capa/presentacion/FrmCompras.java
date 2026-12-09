package com.ferrered.capa.presentacion;

import com.ferrered.capa.datos.entidades.Compra;
import com.ferrered.capa.datos.entidades.DetalleCompra;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.datos.entidades.Proveedor;
import com.ferrered.capa.negocio.CompraController;
import com.ferrered.capa.negocio.ProveedorController;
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
import java.util.List;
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
import javax.swing.table.DefaultTableModel;

/**
 * CUS-05 Registrar compra de mercadería. Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * Flujo:
 *  1. Elegir el proveedor.
 *  2. Escanear o escribir el código y presionar Enter: se muestra el producto y su último costo.
 *  3. Ajustar cantidad y costo unitario (con IGV) y presionar Enter o "Agregar".
 *  4. Confirmar la compra: el stock aumenta y el precio de compra se actualiza.
 * "Cancelar compra" descarta todo sin tocar el inventario (flujo A1).
 *
 * También se abre desde Alertas de stock con los productos a reponer ya cargados.
 */
public class FrmCompras extends FrmBase {

    private final CompraController compraCtrl = new CompraController();
    private final ProveedorController proveedorCtrl = new ProveedorController();

    private Compra compra;
    private Producto productoActual;          // producto encontrado, aún no agregado

    private final JComboBox<Proveedor> cboProveedor = new JComboBox<>();

    private final JTextField txtCodigo = new JTextField(16);
    private final JLabel lblProducto = new JLabel("-");
    private final JSpinner spnCantidad = new JSpinner(new SpinnerNumberModel(1, 1, 99999, 1));
    private final JTextField txtCosto = new JTextField(8);
    private final JButton btnAgregar = new JButton("Agregar");

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Código", "Producto", "Cant.", "Costo unit. (S/)", "Subtotal (S/)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final JButton btnQuitar = new JButton("Quitar producto (Supr)");

    private final JLabel lblSubtotal = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel lblIgv = new JLabel("0.00", SwingConstants.RIGHT);
    private final JLabel lblTotal = new JLabel("0.00", SwingConstants.RIGHT);
    private final JButton btnConfirmar = new JButton("Confirmar compra (F12)");
    private final JButton btnCancelar = new JButton("Cancelar compra");

    /** Compra vacía. */
    public FrmCompras() {
        this(null);
    }

    /** Compra precargada con productos a reponer (desde Alertas de stock). */
    public FrmCompras(List<Producto> sugeridos) {
        super("Registro de Compras");
        setSize(1200, 680);
        setLocationRelativeTo(null);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));
        JPanel arriba = new JPanel(new GridLayout(2, 1, 0, 6));
        arriba.add(crearPanelProveedor());
        arriba.add(crearPanelProducto());
        centro.add(arriba, BorderLayout.NORTH);
        centro.add(crearPanelDetalle(), BorderLayout.CENTER);
        centro.add(crearPanelResumen(), BorderLayout.EAST);
        add(centro, BorderLayout.CENTER);

        cargarProveedores();
        registrarEventos();
        nuevaCompra();

        if (sugeridos != null && !sugeridos.isEmpty()) {
            List<String> omitidos = compraCtrl.agregarSugeridos(compra, sugeridos);
            refrescarDetalle();
            if (!omitidos.isEmpty()) {
                info("No se cargaron por no tener costo registrado: " + String.join(", ", omitidos)
                        + "\nAgréguelos manualmente con su costo.");
            }
        }
    }

    // ================================================================== armado de la vista

    private JPanel crearPanelProveedor() {
        JPanel p = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 0));
        cboProveedor.setPreferredSize(new Dimension(380, 30));
        p.add(etiqueta("Proveedor *:", 'V', cboProveedor));
        p.add(cboProveedor);
        return p;
    }

    private JPanel crearPanelProducto() {
        JPanel p = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 0));
        p.add(etiqueta("Código (F2):", 'C', txtCodigo));
        p.add(txtCodigo);
        lblProducto.setFont(lblProducto.getFont().deriveFont(Font.BOLD));
        lblProducto.setPreferredSize(new Dimension(260, 26));
        p.add(lblProducto);
        p.add(etiqueta("Cantidad:", 'N', spnCantidad));
        spnCantidad.setPreferredSize(new Dimension(80, 30));
        p.add(spnCantidad);
        p.add(etiqueta("Costo unit. con IGV (S/):", 'O', txtCosto));
        p.add(txtCosto);
        p.add(btnAgregar);
        return p;
    }

    private JPanel crearPanelDetalle() {
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(28);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(320);
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        JPanel abajo = new JPanel(new WrapLayout(FlowLayout.LEFT, 0, 0));
        abajo.add(btnQuitar);
        p.add(abajo, BorderLayout.SOUTH);
        return p;
    }

    private JPanel crearPanelResumen() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Resumen"));
        p.setPreferredSize(new Dimension(300, 0));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 8, 6, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        int fila = 0;
        fila = agregar(p, c, fila, new JLabel("Subtotal (S/):"), lblSubtotal);
        fila = agregar(p, c, fila, new JLabel("IGV 18% (S/):"), lblIgv);
        JLabel lblTxtTotal = new JLabel("TOTAL (S/):");
        lblTxtTotal.setFont(lblTxtTotal.getFont().deriveFont(Font.BOLD, 18f));
        lblTotal.setFont(lblTotal.getFont().deriveFont(Font.BOLD, 24f));
        fila = agregar(p, c, fila, lblTxtTotal, lblTotal);

        c.gridx = 0; c.gridy = fila++; c.gridwidth = 2;
        c.insets = new Insets(18, 8, 6, 8);
        btnConfirmar.setFont(btnConfirmar.getFont().deriveFont(Font.BOLD, 15f));
        btnConfirmar.setPreferredSize(new Dimension(0, 46));
        p.add(btnConfirmar, c);
        c.gridy = fila++;
        c.insets = new Insets(6, 8, 6, 8);
        p.add(btnCancelar, c);
        c.gridy = fila;
        c.weighty = 1;
        p.add(new JLabel("<html><small>Al confirmar, el stock aumenta y el precio de compra "
                + "de cada producto se actualiza con el costo ingresado.</small></html>"), c);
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

    private JLabel etiqueta(String texto, char atajo, JComponent campo) {
        JLabel l = new JLabel(texto);
        l.setDisplayedMnemonic(atajo);
        l.setLabelFor(campo);
        return l;
    }

    private void registrarEventos() {
        txtCodigo.addActionListener(e -> buscarProducto());     // Enter del lector USB
        txtCosto.addActionListener(e -> agregarProducto());
        btnAgregar.addActionListener(e -> agregarProducto());
        btnQuitar.addActionListener(e -> quitarProducto());
        btnConfirmar.addActionListener(e -> confirmarCompra());
        btnCancelar.addActionListener(e -> cancelarCompra());

        atajo(KeyEvent.VK_F2, "codigo", () -> txtCodigo.requestFocus());
        atajo(KeyEvent.VK_F12, "confirmar", this::confirmarCompra);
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

    // ================================================================== datos

    private void cargarProveedores() {
        try {
            for (Proveedor p : proveedorCtrl.listarActivos()) {
                cboProveedor.addItem(p);
            }
            cboProveedor.setSelectedIndex(-1);     // obliga a elegirlo
        } catch (Exception ex) {
            error("No se pudieron cargar los proveedores:\n" + ex.getMessage());
        }
    }

    private void nuevaCompra() {
        compra = compraCtrl.nuevaCompra();
        cboProveedor.setSelectedIndex(-1);
        limpiarProducto();
        refrescarDetalle();
    }

    private void limpiarProducto() {
        productoActual = null;
        txtCodigo.setText("");
        lblProducto.setText("-");
        spnCantidad.setValue(1);
        txtCosto.setText("");
        txtCodigo.requestFocusInWindow();
    }

    // ================================================================== acciones

    private void buscarProducto() {
        try {
            productoActual = compraCtrl.buscarProducto(txtCodigo.getText());
            lblProducto.setText(productoActual.getNombre() + "  (stock: " + productoActual.getStockActual() + ")");
            txtCosto.setText(productoActual.getPrecioCompra().toPlainString());   // último costo
            ((JSpinner.DefaultEditor) spnCantidad.getEditor()).getTextField().requestFocus();
        } catch (NegocioException ex) {
            error(ex.getMessage());
            limpiarProducto();
        } catch (Exception ex) {
            error("Error al buscar el producto:\n" + ex.getMessage());
        }
    }

    private void agregarProducto() {
        if (productoActual == null) {
            buscarProducto();
            if (productoActual == null) {
                return;
            }
        }
        try {
            spnCantidad.commitEdit();
            compraCtrl.agregarProducto(compra, productoActual, (Integer) spnCantidad.getValue(),
                    Validador.aDecimal(txtCosto.getText(), "Costo unitario"));
            refrescarDetalle();
            limpiarProducto();
        } catch (NegocioException ex) {
            error(ex.getMessage());
        } catch (java.text.ParseException ex) {
            error("La cantidad debe ser un número entero");
        }
    }

    private void quitarProducto() {
        try {
            compraCtrl.quitarProducto(compra, tabla.getSelectedRow());
            refrescarDetalle();
        } catch (NegocioException ex) {
            error(ex.getMessage());
        }
    }

    private void refrescarDetalle() {
        modelo.setRowCount(0);
        for (DetalleCompra d : compra.getDetalles()) {
            modelo.addRow(new Object[]{
                d.getCodigoBarras(), d.getNombreProducto(), d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal()
            });
        }
        lblSubtotal.setText(compra.getSubtotal().toPlainString());
        lblIgv.setText(compra.getImpuesto().toPlainString());
        lblTotal.setText(compra.getTotal().toPlainString());
    }

    private void confirmarCompra() {
        Proveedor proveedor = (Proveedor) cboProveedor.getSelectedItem();
        try {
            compraCtrl.validarCompra(compra, proveedor);
            if (!confirmar("¿Registrar la compra a " + proveedor.getRazonSocial() + " por S/ "
                    + compra.getTotal() + "?\nEl stock de " + compra.getDetalles().size()
                    + " producto(s) aumentará.")) {
                return;
            }
            List<String> sinMargen = compraCtrl.productosSinMargen(compra);
            int id = compraCtrl.confirmarCompra(compra, proveedor);
            String msg = "Compra N.° " + id + " registrada correctamente.\nEl inventario fue actualizado.";
            if (!sinMargen.isEmpty()) {
                msg += "\n\nATENCIÓN: estos productos tienen un costo igual o mayor a su precio de venta.\n"
                        + "Actualice su precio en Productos:\n- " + String.join("\n- ", sinMargen);
            }
            info(msg);
            nuevaCompra();
        } catch (NegocioException ex) {
            error(ex.getMessage());
        } catch (Exception ex) {
            error("No se pudo registrar la compra. No se guardó ningún cambio.\n" + ex.getMessage());
        }
    }

    /** CUS-05 A1: cancelar descarta la compra sin modificar el inventario. */
    private void cancelarCompra() {
        if (compra.getDetalles().isEmpty()
                || confirmar("¿Cancelar la compra actual?\nNo se registrará nada y el inventario no cambiará.")) {
            nuevaCompra();
        }
    }
}
