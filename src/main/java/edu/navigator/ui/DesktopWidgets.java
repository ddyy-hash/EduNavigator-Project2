package edu.navigator.ui;

import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

final class DesktopWidgets {
    static final Color INK = new Color(24, 38, 59);
    static final Color MUTED = new Color(77, 93, 113);
    static final Color BLUE = new Color(27, 87, 156);
    static final Color LIGHT = new Color(241, 246, 252);
    static final Color BORDER = new Color(213, 224, 236);

    private DesktopWidgets() { }

    static JPanel column() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    static JPanel row(Component... controls) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 6));
        panel.setOpaque(false);
        for (Component control : controls) panel.add(control);
        return panel;
    }

    static JLabel label(String text, int size, boolean bold) {
        var label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size));
        return label;
    }

    static JButton button(String name, Runnable action) {
        var button = new JButton(name);
        button.setMargin(new Insets(6, 12, 6, 12));
        button.addActionListener(event -> action.run());
        return button;
    }

    static JPanel card(LayoutManager layout) {
        var panel = new JPanel(layout);
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), new EmptyBorder(16, 18, 16, 18)));
        return panel;
    }

    static JTextArea text(String value, boolean editable, int rows) {
        JTextArea area = new JTextArea(value, rows, 34);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(editable);
        area.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        area.setForeground(INK);
        area.setMargin(new Insets(6, 8, 6, 8));
        area.setCaretPosition(0);
        return area;
    }

    static JTable table(String[] columns, List<Object[]> rows) {
        var model = new DefaultTableModel(rows.toArray(Object[][]::new), columns) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(model);
        table.setRowHeight(30);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setGridColor(BORDER);
        if (columns.length >= 2 && columns[1].equals("Topic")) {
            table.getColumnModel().getColumn(0).setPreferredWidth(86);
            table.getColumnModel().getColumn(1).setPreferredWidth(230);
        }
        if (columns.length == 4 && columns[3].equals("Question")) {
            table.getColumnModel().getColumn(3).setPreferredWidth(310);
        }
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        return table;
    }

    static JPanel form(String[] labels, JComponent... fields) {
        var form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        var constraints = new GridBagConstraints();
        constraints.insets = new Insets(5, 8, 5, 8);
        constraints.anchor = GridBagConstraints.NORTHWEST;
        for (int i = 0; i < fields.length; i++) {
            constraints.gridy = i;
            constraints.gridx = 0;
            constraints.weightx = 0;
            constraints.fill = GridBagConstraints.NONE;
            JLabel label = new JLabel(labels[i]);
            label.setLabelFor(fields[i]);
            form.add(label, constraints);
            constraints.gridx = 1;
            constraints.weightx = 1;
            constraints.fill = GridBagConstraints.HORIZONTAL;
            form.add(fields[i], constraints);
        }
        return form;
    }
}

