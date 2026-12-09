package edu.sustech.xiangqi.view;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;

public class ModernUI {
    public static final Color BG = new Color(31, 29, 32);
    public static final Color PANEL = new Color(43, 40, 43);
    public static final Color TEXT = new Color(241, 237, 229);
    public static final Color MUTED = new Color(166, 158, 148);
    public static final Color ACCENT = new Color(197, 145, 77);

    public static JButton button(String text, boolean primary) {
        return new ModernButton(text, primary);
    }

    public static JPanel dialogPanel(LayoutManager layout) {
        return makePanel(layout);
    }

    public static void round(JDialog d) {
        d.setBackground(new Color(0, 0, 0, 0));
        d.setShape(new RoundRectangle2D.Double(0, 0, d.getWidth(), d.getHeight(), 18, 18));
    }

    public static void window(JFrame frame, Component content, String title) {
        frame.setUndecorated(true);
        frame.setBackground(new Color(0, 0, 0, 0));
        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(BG);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g.setColor(new Color(78, 72, 73));
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        root.setOpaque(false);
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(7, 15, 5, 8));
        JLabel label = new JLabel(title);
        label.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 13));
        label.setForeground(TEXT);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        buttons.setOpaque(false);
        JButton minimize = button("−", false);
        JButton close = button("×", false);
        minimize.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        close.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        minimize.setBorder(BorderFactory.createEmptyBorder());
        close.setBorder(BorderFactory.createEmptyBorder());
        minimize.setPreferredSize(new Dimension(36, 28));
        close.setPreferredSize(new Dimension(36, 28));
        minimize.addActionListener(e -> frame.setState(JFrame.ICONIFIED));
        close.addActionListener(e -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        buttons.add(minimize);
        buttons.add(close);
        bar.add(label, BorderLayout.CENTER);
        bar.add(buttons, BorderLayout.EAST);
        final Point[] drag = {null};
        MouseAdapter dragger = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                drag[0] = e.getLocationOnScreen();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (drag[0] == null) return;
                Point now = e.getLocationOnScreen();
                frame.setLocation(frame.getX() + now.x - drag[0].x, frame.getY() + now.y - drag[0].y);
                drag[0] = now;
            }
        };
        bar.addMouseListener(dragger);
        bar.addMouseMotionListener(dragger);
        label.addMouseListener(dragger);
        label.addMouseMotionListener(dragger);
        root.add(bar, BorderLayout.NORTH);
        root.add(content, BorderLayout.CENTER);
        frame.setContentPane(root);
    }

    public static void round(JFrame frame) {
        frame.setShape(new RoundRectangle2D.Double(0, 0, frame.getWidth(), frame.getHeight(), 18, 18));
    }

    public static void scroll(JScrollPane pane) {
        pane.setBorder(BorderFactory.createLineBorder(new Color(71, 66, 67)));
        pane.getViewport().setBackground(BG);
        //同时美化垂直和水平滚动条
        styleBar(pane.getVerticalScrollBar(), true);
        styleBar(pane.getHorizontalScrollBar(), false);
    }

    private static void styleBar(JScrollBar bar, boolean vertical) {
        if (vertical) {
            bar.setPreferredSize(new Dimension(10, 0));
        } else {
            bar.setPreferredSize(new Dimension(0, 10)); // 横向滚动条高度
        }
        bar.setUnitIncrement(18);
        bar.setOpaque(false);
        bar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                thumbColor = new Color(105, 96, 88);
                thumbDarkShadowColor = thumbColor;
                thumbHighlightColor = thumbColor;
                thumbLightShadowColor = thumbColor;
                trackColor = BG;
                trackHighlightColor = BG;
            }

            @Override
            protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
                g.setColor(BG);
                g.fillRect(r.x, r.y, r.width, r.height);
            }

            @Override
            protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                if (r.isEmpty() || !scrollbar.isEnabled()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isDragging ? ACCENT
                        : isThumbRollover() ? new Color(143, 128, 112)
                        : thumbColor);
                g2.fillRoundRect(r.x + 2, r.y + 2,
                        Math.max(2, r.width - 4),
                        Math.max(8, r.height - 4), 8, 8);
                g2.dispose();
            }

            @Override
            protected JButton createDecreaseButton(int orientation) {
                return zeroButton();
            }

            @Override
            protected JButton createIncreaseButton(int orientation) {
                return zeroButton();
            }
        });
    }

    private static JButton zeroButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        return b;
    }

    public static boolean confirm(Window parent, String title, String message) {
        JDialog d = dialog(parent, title);
        boolean[] result = {false};
        JPanel root = panel();
        root.add(header(d, title), BorderLayout.NORTH);
        root.add(message(message), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        actions.setOpaque(false);
        JButton cancel = button("取消", false);
        JButton yes = button("确定", true);
        d.getRootPane().setDefaultButton(cancel);
        cancel.addActionListener(e -> d.dispose());
        yes.addActionListener(e -> {
            result[0] = true;
            d.dispose();
        });
        actions.add(cancel);
        actions.add(yes);
        root.add(actions, BorderLayout.SOUTH);
        show(d, root, 390, 180);
        return result[0];
    }

    public static void message(Component parent, String title, String text, boolean error) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog d = dialog(owner, title);
        JPanel root = panel();
        root.add(header(d, title), BorderLayout.NORTH);
        JLabel msg = message(text);
        if (error) msg.setForeground(new Color(232, 139, 119));
        root.add(msg, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        JButton ok = button("知道了", true);
        d.getRootPane().setDefaultButton(ok);
        ok.addActionListener(e -> d.dispose());
        actions.add(ok);
        root.add(actions, BorderLayout.SOUTH);
        show(d, root, 430, 190);
    }

    public static String password(Window parent, String title, String prompt) {
        return inputText(parent, title, prompt, true, "");
    }

    public static String inputText(Window parent, String title, String prompt, boolean isPassword, String lstChar) {
        JDialog d = dialog(parent, title);
        String[] result = {null};
        JPanel root = panel();
        root.add(header(d, title), BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(message(prompt), BorderLayout.NORTH);
        JPasswordField field = new JPasswordField();
        //如果是文本输入就显示输入内容
        if (!isPassword) {
            field.setEchoChar((char) 0);
            field.enableInputMethods(true);
            field.setText(lstChar);
        }
        field.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 15));
        field.setForeground(TEXT);
        field.setCaretColor(TEXT);
        field.setBackground(BG);
        field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(83, 76, 73)), BorderFactory.createEmptyBorder(9, 11, 9, 11)));
        center.add(field, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        actions.setOpaque(false);
        JButton cancel = button("取消", false);
        JButton ok = button("继续", true);
        d.getRootPane().setDefaultButton(ok);
        cancel.addActionListener(e -> d.dispose());
        ok.addActionListener(e -> {
            result[0] = new String(field.getPassword());
            d.dispose();
        });
        actions.add(cancel);
        actions.add(ok);
        root.add(actions, BorderLayout.SOUTH);
        show(d, root, 420, isPassword ? 210 : 230);
        return result[0];
    }

    private static JDialog dialog(Window owner, String title) {
        JDialog d = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        d.setUndecorated(true);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.setBackground(new Color(0, 0, 0, 0));
        return d;
    }

    private static JPanel panel() {
        return makePanel(new BorderLayout(0, 20));
    }

    private static JPanel makePanel(LayoutManager layout) {
        JPanel p = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(PANEL);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g.setColor(new Color(90, 82, 77));
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(17, 20, 18, 20));
        return p;
    }

    private static JPanel header(JDialog d, String title) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel label = new JLabel(title);
        label.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 17));
        label.setForeground(TEXT);
        JButton close = button("×", false);
        close.setPreferredSize(new Dimension(38, 32));
        close.setBorder(BorderFactory.createEmptyBorder());
        close.addActionListener(e -> d.dispose());
        p.add(label, BorderLayout.CENTER);
        p.add(close, BorderLayout.EAST);
        return p;
    }

    private static JLabel message(String text) {
        String safe = text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        JLabel label = new JLabel("<html><div style='width:330px'>" + safe + "</div></html>");
        label.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        label.setForeground(new Color(215, 208, 197));
        label.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        return label;
    }

    private static void show(JDialog d, JPanel root, int width, int height) {
        d.setContentPane(root);
        d.setSize(width, height);
        d.setMinimumSize(new Dimension(width, height));
        round(d);
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
    }

    static final class ModernButton extends JButton {
        private static final long serialVersionUID = 1L;
        private final boolean primary;

        ModernButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
            setForeground(TEXT);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(9, 17, 9, 17));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = primary ? new Color(137, 94, 47) : new Color(57, 53, 54);
            if (getModel().isPressed()) fill = primary ? new Color(105, 72, 37) : new Color(71, 65, 65);
            else if (getModel().isRollover()) fill = primary ? new Color(160, 112, 57) : new Color(75, 69, 68);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.setColor(primary ? new Color(220, 172, 100, 130) : new Color(255, 255, 255, 24));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
