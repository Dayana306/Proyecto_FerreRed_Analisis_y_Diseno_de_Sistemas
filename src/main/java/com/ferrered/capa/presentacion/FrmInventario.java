package com.ferrered.capa.presentacion;

import com.ferrered.capa.datos.entidades.Categoria;
import com.ferrered.capa.datos.entidades.Producto;
import com.ferrered.capa.negocio.InventarioController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * CUS-03 Consultar alertas de stock mínimo. Responsable: Módulo C - Compras, Inventario y Reportes.
 *
 * Muestra los productos con stock actual menor o igual al mínimo, del más urgente al menos urgente.
 * "Generar Solicitud de Compra" (solo Administrador) abre Compras con esos productos ya cargados:
 * si hay filas seleccionadas, solo esas; si no, todas las de la tabla.
 */
public class FrmInventario extends FrmBase {

    private static final Color ROJO = new Color(255, 205, 205);
    private static final Color AMARILLO = new Color(255, 240, 200);

    private final InventarioController controller = new InventarioController();
    private List<Producto> enTabla = new ArrayList<>();

    private final JTextField txtBuscar = new JTextField(20);
    private final JComboBox<Categoria> cboCategoria = new JComboBox<>();
    private final JButton btnActualizar = new JButton("Actualizar");

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Código", "Producto", "Categoría", "Stock actual", "Stock mínimo", "Faltan", "Nivel"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);

    private final JLabel lblResumen = new JLabel();
    private final JButton btnSolicitud = new JButton("Generar Solicitud de Compra");

    public FrmInventario() {
        super("Alertas de Stock Mínimo");
        setSize(1050, 600);
        setLocationRelativeTo(null);

        JPanel filtros = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 0));
        filtros.add(etiqueta("Buscar (nombre o código):", 'B', txtBuscar));
        filtros.add(txtBuscar);
        filtros.add(etiqueta("Categoría:", 'C', cboCategoria));
        filtros.add(cboCategoria);
        filtros.add(btnActualizar);

        tabla.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        tabla.setRowHeight(26);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(280);
        tabla.setDefaultRenderer(Object.class, new RenderNivel());

        lblResumen.setFont(lblResumen.getFont().deriveFont(Font.BOLD));
        btnSolicitud.setFont(btnSolicitud.getFont().deriveFont(Font.BOLD));
        JPanel abajo = new JPanel(new BorderLayout());
        abajo.add(lblResumen, BorderLayout.WEST);
        abajo.add(btnSolicitud, BorderLayout.EAST);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));
        centro.add(filtros, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        centro.add(abajo, BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);

        // Solo el administrador registra compras
        btnSolicitud.setVisible(controller.puedeGenerarSolicitud());

        cargarCategorias();
        txtBuscar.addActionListener(e -> cargar());
        btnActualizar.addActionListener(e -> cargar());
        cboCategoria.addActionListener(e -> cargar());
        btnSolicitud.addActionListener(e -> generarSolicitud());
        cargar();
    }

    private JLabel etiqueta(String texto, char atajo, JComponent campo) {
        JLabel l = new JLabel(texto);
        l.setDisplayedMnemonic(atajo);
        l.setLabelFor(campo);
        return l;
    }

    private void cargarCategorias() {
        Categoria todas = new Categoria();
        todas.setIdCategoria(0);
        todas.setNombre("Todas");
        cboCategoria.addItem(todas);
        try {
            for (Categoria c : controller.listarCategorias()) {
                cboCategoria.addItem(c);
            }
        } catch (Exception ex) {
            error("No se pudieron cargar las categorías:\n" + ex.getMessage());
        }
    }

    /** CUS-03 pasos 2-4 y flujo A1. */
    private void cargar() {
        try {
            Categoria cat = (Categoria) cboCategoria.getSelectedItem();
            enTabla = controller.listarAlertas(txtBuscar.getText(), cat == null ? null : cat.getIdCategoria());
            modelo.setRowCount(0);
            for (Producto p : enTabla) {
                modelo.addRow(new Object[]{
                    p.getCodigoBarras(), p.getNombre(), p.getNombreCategoria(),
                    p.getStockActual(), p.getStockMinimo(), controller.faltante(p), controller.nivel(p)
                });
            }
            boolean hayAlertas = !enTabla.isEmpty();
            lblResumen.setText(hayAlertas ? enTabla.size() + " producto(s) en nivel crítico"
                    : InventarioController.SIN_ALERTAS);
            lblResumen.setForeground(hayAlertas ? new Color(160, 0, 0) : new Color(0, 110, 0));
            btnSolicitud.setEnabled(hayAlertas);
        } catch (Exception ex) {
            error("No se pudieron consultar las alertas:\n" + ex.getMessage());
        }
    }

    /** CUS-03 paso 5: abre Compras con los productos seleccionados (o todos). */
    private void generarSolicitud() {
        int[] filas = tabla.getSelectedRows();
        List<Producto> elegidos = new ArrayList<>();
        if (filas.length == 0) {
            elegidos.addAll(enTabla);
        } else {
            for (int f : filas) {
                elegidos.add(enTabla.get(f));
            }
        }
        if (elegidos.isEmpty()) {
            info(InventarioController.SIN_ALERTAS);
            return;
        }
        new FrmCompras(elegidos).setVisible(true);
    }

    /** Rojo: agotado o bajo el mínimo. Amarillo: justo en el mínimo. */
    private class RenderNivel extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object valor, boolean sel,
                                                       boolean foco, int fila, int col) {
            Component comp = super.getTableCellRendererComponent(t, valor, sel, foco, fila, col);
            if (!sel && fila < enTabla.size()) {
                Producto p = enTabla.get(fila);
                comp.setBackground(p.getStockActual() < p.getStockMinimo() ? ROJO : AMARILLO);
            }
            return comp;
        }
    }
}
