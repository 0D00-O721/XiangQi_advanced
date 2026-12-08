package edu.sustech.xiangqi.view;

import edu.sustech.xiangqi.model.Board;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

// 窗口
public final class ChessFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    static final Color CREAM = ModernUI.TEXT;
    static final Color RC = new Color(150, 62, 55);
    static final Color KC = new Color(67, 69, 75);
    static final Color JC = new Color(161, 95, 49);
    static final Color GC = new Color(91, 82, 68);

    private final BoardPanel bp;
    private final RoundLabel lab;
    private static RoundLabel dsReply;
    private JLabel dsIcon;
    private final JLabel playersLab;
    private final JLabel moveCountLab;
    private final DefaultListModel<String> moveModel;
    private final JList<String> moveList;
    private int moveCount;
    private final JButton btn;
    private final JButton agentBtn;
    private final JButton saveBtn;
    private final JButton loadBtn;
    private final JButton setAPIkey;
    private final JButton setCharacter;
    private Runnable APIkeyAct;
    private Runnable CharAct;
    private Runnable act;
    private Runnable agentAct;
    private Runnable closeAct;
    private Runnable saveAct;
    private Runnable loadAct;

    public ChessFrame(Board b) {
        super("中国象棋");
        bp = new BoardPanel(b);
        lab = new RoundLabel("红方走棋");
        dsReply = new RoundLabel("请红方下棋~");
        playersLab = new JLabel("红方：游客  ·  黑方：本地玩家");
        moveCountLab = new JLabel("0 步");
        moveModel = new DefaultListModel<>();
        moveList = new JList<>(moveModel);
        btn = ModernUI.button("重新开始", false);
        agentBtn = ModernUI.button("再次请求AI", false);
        saveBtn = ModernUI.button("存档", false);
        loadBtn = ModernUI.button("读档", false);
        setAPIkey = ModernUI.button("配置API-key", true);
        setCharacter = ModernUI.button("配置AI人设", true);

        JPanel root = new JPanel(new BorderLayout());
        JPanel subRoot = new JPanel(new BorderLayout());
        subRoot.add(top(), BorderLayout.NORTH);     // 顶部面板的第一行
        subRoot.add(subTop(), BorderLayout.SOUTH);  // 顶部面板的第二行

        subRoot.setBackground(ModernUI.BG);
        subRoot.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));

        root.setBackground(ModernUI.BG);
        root.setBorder(BorderFactory.createEmptyBorder(0, 8, 32, 18));
        root.add(subRoot, BorderLayout.NORTH);
        root.add(bp, BorderLayout.CENTER);
        root.add(historyPanel(), BorderLayout.EAST);

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dispose();
                if (closeAct != null) closeAct.run();
            }
        });
        ModernUI.window(this, root, "中国象棋 · 对局");
        pack();
        ModernUI.round(this);
        setResizable(false);
        setLocationRelativeTo(null);

        bp.addPropertyChangeListener("redTurn", e -> turn());
        turn();
        clearMoves();
    }

    private JPanel historyPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setPreferredSize(new Dimension(290, 0));
        panel.setBackground(ModernUI.PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(75, 70, 72)),
                BorderFactory.createEmptyBorder(16, 15, 15, 15)));
        JPanel title = new JPanel(new BorderLayout());
        title.setOpaque(false);
        JLabel heading = new JLabel("对局记录");
        heading.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 18));
        heading.setForeground(CREAM);
        moveCountLab.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        moveCountLab.setForeground(ModernUI.ACCENT);
        title.add(heading, BorderLayout.WEST);
        title.add(moveCountLab, BorderLayout.EAST);
        moveList.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        moveList.setBackground(ModernUI.BG);
        moveList.setSelectionBackground(new Color(79, 69, 59));
        moveList.setSelectionForeground(CREAM);
        moveList.setFixedCellHeight(32);
        moveList.setBorder(BorderFactory.createEmptyBorder(5, 4, 5, 4));
        moveList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                label.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
                label.setForeground(selected ? CREAM : String.valueOf(value).contains("红方") ? new Color(224, 126, 104) : new Color(205, 195, 174));
                label.setBackground(selected ? new Color(79, 69, 59) : ModernUI.BG);
                label.setBorder(BorderFactory.createEmptyBorder(4, 7, 4, 7));
                return label;
            }
        });
        JScrollPane scroll = new JScrollPane(moveList);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        ModernUI.scroll(scroll);
        JLabel hint = new JLabel("坐标：行,列（左上为 1,1）");
        hint.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 11));
        hint.setForeground(ModernUI.MUTED);
        JPanel content = new JPanel(new BorderLayout(0, 9));
        content.setOpaque(false);
        content.add(title, BorderLayout.NORTH);
        content.add(scroll, BorderLayout.CENTER);
        panel.add(content, BorderLayout.CENTER);
        panel.add(hint, BorderLayout.SOUTH);
        return panel;
    }

    public void addMove(String text) {
        moveCount++;
        moveModel.addElement(moveCount + ". " + text);
        moveCountLab.setText(moveCount + " 步");
        moveList.ensureIndexIsVisible(moveModel.getSize() - 1);
    }

    public void clearMoves() {
        clearMoves("棋局开始，等待红方落子");
    }

    public void clearMoves(String note) {
        moveCount = 0;
        moveModel.clear();
        moveCountLab.setText("0 步");
        moveModel.addElement(note);
    }

    public static void modifyReply(String s, boolean isThinking) {
        if (isThinking) dsReply.setBackground(new Color(96, 96, 96));
        else dsReply.setBackground(CREAM);
        dsReply.setText(s);
    }

    //info: 顶部按钮面板
    private JPanel top() {
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(BorderFactory.createEmptyBorder(16, 10, 12, 10));

        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.X_AXIS));

        lab.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        lab.setForeground(CREAM);
        lab.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        lab.setPreferredSize(new Dimension(126, 29));//文字长短不跳动
        lab.setAlignmentY(Component.CENTER_ALIGNMENT);

        playersLab.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        playersLab.setForeground(ModernUI.ACCENT);
        playersLab.setBorder(BorderFactory.createEmptyBorder(6, 2, 6, 2));

        btn.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        btn.setForeground(CREAM);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 15, 5, 15));
        btn.setAlignmentY(Component.CENTER_ALIGNMENT);
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                btn.setForeground(Color.WHITE);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.setForeground(CREAM);
            }
        });
        btn.addActionListener(e -> {
            if (act != null) act.run();
        });

        box.add(lab);
        box.add(Box.createHorizontalStrut(10));

        agentBtn.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        agentBtn.setForeground(CREAM);
        agentBtn.setFocusPainted(false);
        agentBtn.setContentAreaFilled(false);
        agentBtn.setOpaque(false);
        agentBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        agentBtn.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
        agentBtn.setAlignmentY(Component.CENTER_ALIGNMENT);
        agentBtn.setVisible(false);
        agentBtn.addActionListener(e -> {
            if (agentAct != null) agentAct.run();
        });
        box.add(agentBtn);
        box.add(Box.createHorizontalStrut(8));

        JButton[] archiveButtons = {saveBtn, loadBtn};
        for (int i = 0; i < archiveButtons.length; i++) {
            JButton archive = archiveButtons[i];
            archive.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
            archive.setForeground(CREAM);
            archive.setFocusPainted(false);
            archive.setContentAreaFilled(false);
            archive.setOpaque(false);
            archive.setCursor(new Cursor(Cursor.HAND_CURSOR));
            archive.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
            archive.setAlignmentY(Component.CENTER_ALIGNMENT);
            archive.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    archive.setForeground(Color.WHITE);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    archive.setForeground(CREAM);
                }
            });
            box.add(archive);
            box.add(Box.createHorizontalStrut(8));
        }
        saveBtn.addActionListener(e -> {
            if (saveAct != null) saveAct.run();
        });
        loadBtn.addActionListener(e -> {
            if (loadAct != null) loadAct.run();
        });

        // 认输 / 和棋
        String[] ns = {"认输", "和棋"};
        for (int i = 0; i < ns.length; i++) {
            final JButton bt = ModernUI.button(ns[i], false);
            final int k = i;
            bt.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
            bt.setForeground(CREAM);
            bt.setFocusPainted(false);
            bt.setContentAreaFilled(false);
            bt.setOpaque(false);
            bt.setCursor(new Cursor(Cursor.HAND_CURSOR));
            bt.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
            bt.setAlignmentY(Component.CENTER_ALIGNMENT);
            bt.addActionListener(e -> ask(k));
            bt.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    bt.setForeground(Color.WHITE);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    bt.setForeground(CREAM);
                }
            });
            box.add(bt);
            box.add(Box.createHorizontalStrut(8));
        }
        box.add(btn);
        head.add(box, BorderLayout.EAST);
        head.add(playersLab, BorderLayout.WEST);
        return head;
    }

    //info: DS对局专有面板
    private JPanel subTop() {
        JPanel subRow = new JPanel(new BorderLayout());
        subRow.setOpaque(false);
        subRow.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 44));

        JPanel Rbox = new JPanel();
        JPanel Lbox = new JPanel();
        Rbox.setOpaque(false);
        Lbox.setOpaque(false);
        Rbox.setLayout(new BoxLayout(Rbox, BoxLayout.X_AXIS));
        Lbox.setLayout(new BoxLayout(Lbox, BoxLayout.X_AXIS));

        var url = ChessFrame.class.getResource("/images/DSicon.png");
        ImageIcon dsicon = new ImageIcon(url);
        Image scaled = dsicon.getImage().getScaledInstance(36, 36, Image.SCALE_SMOOTH);
        dsIcon = new JLabel(new ImageIcon(scaled));

        Lbox.add(dsIcon, BorderLayout.WEST);

        dsReply.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 18));
        dsReply.setFont(dsReply.getFont().deriveFont(Font.BOLD));
        dsReply.setBackground(CREAM);
        dsReply.setForeground(new Color(0, 50, 130));
        dsReply.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        dsReply.setAlignmentY(Component.CENTER_ALIGNMENT);

        Lbox.add(dsReply, BorderLayout.EAST);

        setAPIkey.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        setAPIkey.setForeground(CREAM);
        setAPIkey.setFocusPainted(false);
        setAPIkey.setContentAreaFilled(false);
        setAPIkey.setOpaque(false);
        setAPIkey.setCursor(new Cursor(Cursor.HAND_CURSOR));
        setAPIkey.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
        setAPIkey.setAlignmentY(Component.CENTER_ALIGNMENT);
        setAPIkey.setVisible(false);
        setAPIkey.addActionListener(e -> {
            if (APIkeyAct != null) APIkeyAct.run();
        });
        Rbox.add(setAPIkey);
        Rbox.add(Box.createHorizontalStrut(8));

        setCharacter.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        setCharacter.setForeground(CREAM);
        setCharacter.setFocusPainted(false);
        setCharacter.setContentAreaFilled(false);
        setCharacter.setOpaque(false);
        setCharacter.setCursor(new Cursor(Cursor.HAND_CURSOR));
        setCharacter.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
        setCharacter.setAlignmentY(Component.CENTER_ALIGNMENT);
        setCharacter.setVisible(false);
        setCharacter.addActionListener(e -> {
            if (CharAct != null) CharAct.run();
        });
        Rbox.add(setCharacter);
        Rbox.add(Box.createHorizontalStrut(8));

        subRow.add(Rbox, BorderLayout.EAST);
        subRow.add(Lbox, BorderLayout.WEST);

        return subRow;
    }

    void turn() {
        lab.setText(bp.status());
        if (bp.res != 0) lab.setBackground(GC);
        else if (bp.jr >= 0) lab.setBackground(JC);
        else lab.setBackground(bp.b.Redturn ? RC : KC);
        lab.repaint();
    }

    // 认输 / 和棋
    private void ask(int k) {
        if (bp.res != 0) return;
        String who = bp.b.Redturn ? "红方" : "黑方";
        String s = k == 0 ? who + "确认认输？" : "双方同意和棋？";
        if (!ModernUI.confirm(this, "确认操作", s)) return;
        if (k == 0) bp.end(bp.b.Redturn ? 2 : 1, "认输");
        else bp.end(3, null);
    }

    public BoardPanel getBoardPanel() {
        return bp;
    }

    public void setOnRestart(Runnable r) {
        act = r;
    }

    public void setOnClose(Runnable r) {
        closeAct = r;
    }

    public void setAgentMode(boolean on) {
        dsIcon.setVisible(on);
        dsReply.setVisible(on);
        agentBtn.setVisible(on);
        setAPIkey.setVisible(on);
        setCharacter.setVisible(on);
        pack();
        setLocationRelativeTo(null);
    }

    public void setOnAgentRequest(Runnable r) {
        agentAct = r;
    }

    public void setOnAPIkey(Runnable r) {
        APIkeyAct = r;
    }

    public void setOnChar(Runnable r) {
        CharAct = r;
    }

    public void setArchiveUser(String user) {
        saveBtn.setEnabled(user != null);
        loadBtn.setEnabled(user != null);
        if (user == null) {
            saveBtn.setToolTipText("登录后可保存棋局");
            loadBtn.setToolTipText("登录后可读取棋局");
        }
    }

    public void setPlayers(String red, String black) {
        playersLab.setText("红方：" + red + "  ·  黑方：" + black);
    }

    public void setOnSave(Runnable r) {
        saveAct = r;
    }

    public void setOnLoad(Runnable r) {
        loadAct = r;
    }

    static final class RoundLabel extends JLabel {
        private static final long serialVersionUID = 1L;

        RoundLabel(String s) {
            super(s);
            setOpaque(false);
            setHorizontalAlignment(SwingConstants.CENTER);
            setBackground(KC);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getBackground());
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g.setColor(new Color(255, 255, 255, 30));
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
