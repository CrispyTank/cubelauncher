package com.cubelauncher.desktop;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Insets;

/** 深色主题：炭灰底 + 橙色强调（与项目图标同一套配色）。 */
public final class Theme {

    public static final Color BG = new Color(0x1E1F22);
    public static final Color SIDEBAR = new Color(0x232529);
    public static final Color PANEL = new Color(0x2B2D31);
    public static final Color CARD = new Color(0x313338);
    public static final Color LINE = new Color(0x3F4147);
    public static final Color ACCENT = new Color(0xE8762A);
    public static final Color ACCENT_DARK = new Color(0xC85F1C);
    public static final Color TEXT = new Color(0xE9EAEC);
    public static final Color MUTED = new Color(0x9AA0A6);
    public static final Color OK = new Color(0x59C36A);
    public static final Color WARN = new Color(0xE5B454);
    public static final Color ERR = new Color(0xE5484D);

    private static final String[] FONT_CANDIDATES = {
            "Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC",
            "Source Han Sans SC", "WenQuanYi Micro Hei", "SansSerif"
    };

    public static Font font(int size, boolean bold) {
        String chosen = null;
        String[] available = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        for (String cand : FONT_CANDIDATES) {
            for (String a : available) {
                if (a.equalsIgnoreCase(cand)) {
                    chosen = a;
                    break;
                }
            }
            if (chosen != null) break;
        }
        if (chosen == null) chosen = "SansSerif";
        return new Font(chosen, bold ? Font.BOLD : Font.PLAIN, size);
    }

    public static void apply() {
        Font base = font(13, false);
        UIManager.put("Label.font", base);
        UIManager.put("Button.font", base);
        UIManager.put("TextField.font", base);
        UIManager.put("TextArea.font", font(12, false));
        UIManager.put("ComboBox.font", base);
        UIManager.put("Table.font", base);
        UIManager.put("TableHeader.font", font(12, false));
        UIManager.put("TabbedPane.font", font(14, false));
        UIManager.put("CheckBox.font", base);
        UIManager.put("Spinner.font", base);
        UIManager.put("List.font", base);

        UIManager.put("Panel.background", PANEL);
        UIManager.put("OptionPane.background", PANEL);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("CheckBox.background", PANEL);
        UIManager.put("CheckBox.foreground", TEXT);
        UIManager.put("Table.background", PANEL);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.selectionBackground", new Color(0x464A52));
        UIManager.put("Table.selectionForeground", Color.WHITE);
        UIManager.put("Table.gridColor", LINE);
        UIManager.put("TableHeader.background", SIDEBAR);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TextField.background", SIDEBAR);
        UIManager.put("TextField.foreground", TEXT);
        UIManager.put("TextField.caretForeground", ACCENT);
        UIManager.put("TextArea.background", SIDEBAR);
        UIManager.put("TextArea.foreground", new Color(0xC9CDD3));
        UIManager.put("ComboBox.background", SIDEBAR);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("ComboBox.selectionBackground", new Color(0x464A52));
        UIManager.put("List.background", PANEL);
        UIManager.put("List.foreground", TEXT);
        UIManager.put("List.selectionBackground", new Color(0x464A52));
        UIManager.put("ScrollPane.background", PANEL);
        UIManager.put("Viewport.background", PANEL);
        UIManager.put("TabbedPane.background", PANEL);
        UIManager.put("TabbedPane.foreground", TEXT);
        UIManager.put("TabbedPane.selected", CARD);
        UIManager.put("TabbedPane.contentAreaColor", new ColorUIResource(LINE));
        UIManager.put("ProgressBar.background", SIDEBAR);
        UIManager.put("ProgressBar.foreground", ACCENT);
        UIManager.put("ProgressBar.selectionForeground", Color.WHITE);
        UIManager.put("ProgressBar.selectionBackground", Color.WHITE);
        UIManager.put("SplitPane.background", PANEL);
        UIManager.put("SplitPaneDivider.draggingColor", ACCENT);
        UIManager.put("ToolTip.background", CARD);
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("OptionPane.buttonFont", base);
    }

    public static JButton primary(String text) {
        JButton b = new JButton(text);
        style(b, ACCENT, ACCENT_DARK, Color.WHITE);
        return b;
    }

    public static JButton secondary(String text) {
        JButton b = new JButton(text);
        style(b, CARD, new Color(0x3D4046), TEXT);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE),
                new EmptyBorder(6, 14, 6, 14)));
        return b;
    }

    private static void style(JButton b, Color bg, Color hover, Color fg) {
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setOpaque(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(7, 16, 7, 16));
        b.setFont(font(13, true));
        b.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent e) {
                if (b.isEnabled()) b.setBackground(hover);
            }

            public void mouseExited(java.awt.event.MouseEvent e) {
                b.setBackground(bg);
            }
        });
    }

    public static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font(size, bold));
        l.setForeground(color);
        return l;
    }

    public static void card(JComponent c) {
        c.setBackground(CARD);
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE),
                new EmptyBorder(12, 14, 12, 14)));
    }

    public static JComponent gap(int w) {
        JComponent c = new javax.swing.Box.Filler(new java.awt.Dimension(w, 1),
                new java.awt.Dimension(w, 1), new java.awt.Dimension(w, 1));
        return c;
    }

    public static Insets pad(int t, int l, int b, int r) {
        return new Insets(t, l, b, r);
    }

    /** 让 JComboBox 在深色主题下也保持深色（含下拉列表）。 */
    public static void styleCombo(javax.swing.JComboBox<?> combo) {
        combo.setBackground(SIDEBAR);
        combo.setForeground(TEXT);
        combo.setBorder(BorderFactory.createLineBorder(LINE));
        combo.setOpaque(true);
        combo.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                                                                  int index, boolean selected, boolean focus) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                l.setBackground(selected ? new Color(0x464A52) : SIDEBAR);
                l.setForeground(TEXT);
                l.setBorder(new EmptyBorder(4, 8, 4, 8));
                l.setOpaque(true);
                return l;
            }
        });
    }

    /** JSpinner 的编辑器是内部 JTextField，需要单独染色，否则会出现白底黑字。 */
    public static void styleSpinner(javax.swing.JSpinner spinner) {
        spinner.setBackground(SIDEBAR);
        spinner.setBorder(BorderFactory.createLineBorder(LINE));
        javax.swing.JComponent editor = spinner.getEditor();
        if (editor instanceof javax.swing.JSpinner.DefaultEditor) {
            JTextField tf = ((javax.swing.JSpinner.DefaultEditor) editor).getTextField();
            tf.setBackground(SIDEBAR);
            tf.setForeground(TEXT);
            tf.setCaretColor(ACCENT);
            tf.setBorder(new EmptyBorder(4, 6, 4, 6));
        }
    }

    public static JTextField field(String hint) {
        JTextField f = new HintField(hint);
        f.setBackground(SIDEBAR);
        f.setForeground(TEXT);
        f.setCaretColor(ACCENT);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE), new EmptyBorder(5, 8, 5, 8)));
        return f;
    }

    /** 带占位提示的输入框。 */
    public static final class HintField extends JTextField {
        private final String hint;

        public HintField(String hint) {
            this.hint = hint;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && !isFocusOwner()) {
                g.setColor(MUTED);
                g.setFont(font(12, false));
                Insets in = getInsets();
                g.drawString(hint, in.left, getHeight() / 2 + 5);
            }
        }
    }
}
