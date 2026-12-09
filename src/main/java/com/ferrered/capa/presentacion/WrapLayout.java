package com.ferrered.capa.presentacion;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/**
 * FlowLayout que pasa a la siguiente línea cuando los componentes no caben Y además
 * reserva el alto de esas líneas extra.
 *
 */
public class WrapLayout extends FlowLayout {

    public WrapLayout(int align, int hgap, int vgap) {
        super(align, hgap, vgap);
    }

    /** Último alto calculado: si cambia al redimensionar la ventana, se vuelve a acomodar. */
    private int ultimoAlto = -1;

    @Override
    public Dimension preferredLayoutSize(Container target) {
        return calcular(target, true);
    }

    @Override
    public void layoutContainer(Container target) {
        super.layoutContainer(target);
        int alto = calcular(target, true).height;
        if (alto != ultimoAlto) {
            ultimoAlto = alto;
            SwingUtilities.invokeLater(() -> {
                target.invalidate();
                Container ventana = SwingUtilities.getWindowAncestor(target);
                if (ventana != null) {
                    ventana.validate();
                }
            });
        }
    }

    @Override
    public Dimension minimumLayoutSize(Container target) {
        Dimension min = calcular(target, false);
        min.width -= getHgap() + 1;
        return min;
    }

    private Dimension calcular(Container target, boolean preferido) {
        synchronized (target.getTreeLock()) {
            // Ancho disponible: el del contenedor o, si aún no tiene tamaño, el de su ventana
            Container ref = target;
            while (ref.getSize().width == 0 && ref.getParent() != null) {
                ref = ref.getParent();
            }
            int anchoMax = ref.getSize().width;
            if (anchoMax == 0) {
                anchoMax = Integer.MAX_VALUE;
            }
            Insets in = target.getInsets();
            int hgap = getHgap();
            int vgap = getVgap();
            anchoMax -= in.left + in.right + hgap * 2;

            Dimension total = new Dimension(0, 0);
            int anchoFila = 0;
            int altoFila = 0;
            for (Component c : target.getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                Dimension d = preferido ? c.getPreferredSize() : c.getMinimumSize();
                if (anchoFila + d.width > anchoMax) {
                    agregarFila(total, anchoFila, altoFila);
                    anchoFila = 0;
                    altoFila = 0;
                }
                if (anchoFila != 0) {
                    anchoFila += hgap;
                }
                anchoFila += d.width;
                altoFila = Math.max(altoFila, d.height);
            }
            agregarFila(total, anchoFila, altoFila);

            total.width += in.left + in.right + hgap * 2;
            total.height += in.top + in.bottom + vgap * 2;

            // Dentro de un JScrollPane, no forzar más ancho que el visible
            Container scroll = (Container) SwingUtilities.getAncestorOfClass(JScrollPane.class, target);
            if (scroll != null && target.isValid()) {
                total.width -= hgap + 1;
            }
            return total;
        }
    }

    private void agregarFila(Dimension total, int anchoFila, int altoFila) {
        total.width = Math.max(total.width, anchoFila);
        if (total.height > 0) {
            total.height += getVgap();
        }
        total.height += altoFila;
    }
}
