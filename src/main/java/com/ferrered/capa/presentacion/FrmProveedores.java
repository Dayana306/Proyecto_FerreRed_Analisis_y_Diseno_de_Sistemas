package com.ferrered.capa.presentacion;

import com.ferrered.capa.datos.entidades.Proveedor;
import com.ferrered.capa.negocio.ProveedorController;
import com.ferrered.capa.negocio.util.NegocioException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * RF-10 Gestionar proveedores. Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * Uso:
 *  - "Nuevo": limpia el formulario.
 *  - Clic en una fila: carga el proveedor para editarlo.
 *  - "Desactivar"/"Activar": un proveedor desactivado no aparece al registrar compras.
 * Las filas grises son proveedores desactivados.
 */
public class FrmProveedores extends FrmBase {

    private static final Color GRIS = new Color(225, 225, 225);

    private final ProveedorController controller = new ProveedorController();

    private List<Proveedor> todos = new ArrayList<>();
    private List<Proveedor> enTabla = new ArrayList<>();
    private Proveedor seleccionado = null;          // null = registrando uno nuevo

    private final JTextField txtBuscar = new JTextField(24);

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"RUC", "Razón social", "Teléfono", "Correo", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);

    private final JLabel lblModo = new JLabel();
    private final JTextField txtRuc = new JTextField(16);
    private final JTextField txtRazonSocial = new JTextField(16);
    private final JTextField txtTelefono = new JTextField(16);
    private final JTextField txtDireccion = new JTextField(16);
    private final JTextField txtEmail = new JTextField(16);

    private final JButton btnNuevo = new JButton("Nuevo");
    private final JButton btnGuardar = new JButton("Guardar");
    private final JButton btnEstado = new JButton("Desactivar");

    public FrmProveedores() {
        super("Proveedores");
        setSize(1100, 600);
        setLocationRelativeTo(null);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));
        centro.add(crearPanelBusqueda(), BorderLayout.NORTH);
        centro.add(crearPanelTabla(), BorderLayout.CENTER);
        centro.add(crearPanelFormulario(), BorderLayout.EAST);
        add(centro, BorderLayout.CENTER);

        registrarEventos();
        cargarProveedores();
        modoNuevo();
    }

    // ================================================================== armado de la vista

    private JPanel crearPanelBusqueda() {
        JPanel p = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 0));
        p.add(etiqueta("Buscar (RUC o razón social):", 'B', txtBuscar));
        p.add(txtBuscar);
        return p;
    }

    private JScrollPane crearPanelTabla() {
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(26);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(260);
        tabla.setDefaultRenderer(Object.class, new RenderInactivo());
        return new JScrollPane(tabla);
    }

    private JPanel crearPanelFormulario() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Datos del proveedor"));
        p.setPreferredSize(new Dimension(380, 0));

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 8, 5, 8);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        int fila = 0;
        c.gridx = 0; c.gridy = fila++; c.gridwidth = 2;
        lblModo.setFont(lblModo.getFont().deriveFont(Font.BOLD));
        p.add(lblModo, c);
        c.gridwidth = 1;

        fila = agregarCampo(p, c, fila, etiqueta("RUC *", 'R', txtRuc), txtRuc);
        fila = agregarCampo(p, c, fila, etiqueta("Razón social *", 'S', txtRazonSocial), txtRazonSocial);
        fila = agregarCampo(p, c, fila, etiqueta("Teléfono", 'T', txtTelefono), txtTelefono);
        fila = agregarCampo(p, c, fila, etiqueta("Dirección", 'D', txtDireccion), txtDireccion);
        fila = agregarCampo(p, c, fila, etiqueta("Correo", 'O', txtEmail), txtEmail);

        JPanel botones = new JPanel(new GridLayout(1, 3, 8, 0));
        botones.add(btnNuevo);
        botones.add(btnGuardar);
        botones.add(btnEstado);
        c.gridx = 0; c.gridy = fila++; c.gridwidth = 2;
        c.insets = new Insets(16, 8, 5, 8);
        p.add(botones, c);

        c.gridy = fila;
        c.weighty = 1;
        p.add(new JLabel("<html><small>* obligatorio. Filas grises: proveedores desactivados.</small></html>"), c);
        return p;
    }

    private int agregarCampo(JPanel p, GridBagConstraints c, int fila, JLabel lbl, JComponent campo) {
        c.gridx = 0; c.gridy = fila; c.weightx = 0;
        p.add(lbl, c);
        c.gridx = 1; c.weightx = 1;
        p.add(campo, c);
        return fila + 1;
    }

    /** Etiqueta con atajo de teclado Alt+letra (accesibilidad, RSU). */
    private JLabel etiqueta(String texto, char atajo, JComponent campo) {
        JLabel l = new JLabel(texto);
        l.setDisplayedMnemonic(atajo);
        l.setLabelFor(campo);
        return l;
    }

    private void registrarEventos() {
        txtBuscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { mostrarEnTabla(); }
            @Override public void removeUpdate(DocumentEvent e) { mostrarEnTabla(); }
            @Override public void changedUpdate(DocumentEvent e) { mostrarEnTabla(); }
        });
        btnNuevo.addActionListener(e -> modoNuevo());
        btnGuardar.addActionListener(e -> guardar());
        btnEstado.addActionListener(e -> cambiarEstado());
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                cargarSeleccionado();
            }
        });
    }

    // ================================================================== datos

    private void cargarProveedores() {
        try {
            todos = controller.listar();
            mostrarEnTabla();
        } catch (Exception ex) {
            error("No se pudo cargar la lista de proveedores:\n" + ex.getMessage());
        }
    }

    private void mostrarEnTabla() {
        enTabla = controller.filtrar(todos, txtBuscar.getText());
        modelo.setRowCount(0);
        for (Proveedor p : enTabla) {
            modelo.addRow(new Object[]{
                p.getRuc(), p.getRazonSocial(),
                p.getTelefono() == null ? "" : p.getTelefono(),
                p.getEmail() == null ? "" : p.getEmail(),
                p.isEstado() ? "Activo" : "Inactivo"
            });
        }
    }

    private void modoNuevo() {
        seleccionado = null;
        tabla.clearSelection();
        txtRuc.setText("");
        txtRazonSocial.setText("");
        txtTelefono.setText("");
        txtDireccion.setText("");
        txtEmail.setText("");
        btnEstado.setText("Desactivar");
        btnEstado.setEnabled(false);
        lblModo.setText("Nuevo proveedor");
        txtRuc.requestFocus();
    }

    private void cargarSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= enTabla.size()) {
            return;
        }
        seleccionado = enTabla.get(fila);
        txtRuc.setText(seleccionado.getRuc());
        txtRazonSocial.setText(seleccionado.getRazonSocial());
        txtTelefono.setText(seleccionado.getTelefono() == null ? "" : seleccionado.getTelefono());
        txtDireccion.setText(seleccionado.getDireccion() == null ? "" : seleccionado.getDireccion());
        txtEmail.setText(seleccionado.getEmail() == null ? "" : seleccionado.getEmail());
        btnEstado.setText(seleccionado.isEstado() ? "Desactivar" : "Activar");
        btnEstado.setEnabled(true);
        lblModo.setText("Editando: " + seleccionado.getRazonSocial());
    }

    // ================================================================== acciones

    private void guardar() {
        Proveedor p = new Proveedor();
        if (seleccionado != null) {
            p.setIdProveedor(seleccionado.getIdProveedor());
            p.setEstado(seleccionado.isEstado());
        }
        p.setRuc(txtRuc.getText());
        p.setRazonSocial(txtRazonSocial.getText());
        p.setTelefono(txtTelefono.getText());
        p.setDireccion(txtDireccion.getText());
        p.setEmail(txtEmail.getText());
        try {
            if (seleccionado == null) {
                controller.registrar(p);
                info("Proveedor registrado correctamente");
            } else {
                controller.modificar(p);
                info("Proveedor modificado correctamente");
            }
            cargarProveedores();
            modoNuevo();
        } catch (NegocioException ex) {
            error(ex.getMessage());
        } catch (Exception ex) {
            error("Error al guardar el proveedor:\n" + ex.getMessage());
        }
    }

    private void cambiarEstado() {
        if (seleccionado == null) {
            error("Seleccione un proveedor de la lista");
            return;
        }
        boolean activar = !seleccionado.isEstado();
        String detalle = activar ? "Volverá a aparecer al registrar compras."
                : "Ya no aparecerá al registrar compras, pero se conserva su historial.";
        if (!confirmar("¿Desea " + (activar ? "activar" : "desactivar") + " a \""
                + seleccionado.getRazonSocial() + "\"?\n" + detalle)) {
            return;
        }
        try {
            controller.cambiarEstado(seleccionado.getIdProveedor(), activar);
            info("Proveedor " + (activar ? "activado" : "desactivado"));
            cargarProveedores();
            modoNuevo();
        } catch (Exception ex) {
            error("No se pudo cambiar el estado:\n" + ex.getMessage());
        }
    }

    /** Pinta en gris los proveedores desactivados. */
    private class RenderInactivo extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object valor, boolean sel,
                                                       boolean foco, int fila, int col) {
            Component comp = super.getTableCellRendererComponent(t, valor, sel, foco, fila, col);
            if (!sel) {
                boolean inactivo = fila < enTabla.size() && !enTabla.get(fila).isEstado();
                comp.setBackground(inactivo ? GRIS : t.getBackground());
            }
            return comp;
        }
    }
}
