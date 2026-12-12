package edu.sustech.xiangqi.view;

import edu.sustech.xiangqi.AccountStore;
import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.search.Searcher;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;

// 窗口
public final class ChessFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    //颜色预设
    static final Color CREAM = ModernUI.TEXT;
    static final Color RC = new Color(150, 62, 55);
    static final Color KC = new Color(67, 69, 75);
    static final Color JC = new Color(161, 95, 49);
    static final Color GC = new Color(91, 82, 68);

    //面板层
    private final BoardPanel bp;
    //优势曲线面板
    private final ScoreChart chart = new ScoreChart();
    //文字标签
    private final RoundLabel lab;
    private static RoundLabel dsReply;
    private JLabel dsIcon;
    private final JLabel playersLab;
    private final JLabel moveCountLab;
    //步数显示
    private final DefaultListModel<String> moveModel;
    private final JList<String> moveList;
    private final String[] moveStep;
    private int moveCount;
    //按钮及行为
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
        playersLab = new JLabel("[红方] 游客  vs  [黑方] 本地玩家");
        moveCountLab = new JLabel("0 步");
        moveModel = new DefaultListModel<>();
        moveList = new JList<>(moveModel);
        moveStep = new String[11451];
        btn = ModernUI.button("重新开始", false);
        agentBtn = ModernUI.button("再次请求AI", false);
        saveBtn = ModernUI.button("存档", false);
        loadBtn = ModernUI.button("读档", false);
        setAPIkey = ModernUI.button("配置API-key", true);
        setCharacter = ModernUI.button("配置AI人设", true);

        //面板层：root顶部面板 subRoot：DS对战专属面板
        JPanel root = new JPanel(new BorderLayout());
        JPanel subRoot = new JPanel(new BorderLayout());
        //subRoot设置
        subRoot.add(top(), BorderLayout.NORTH);     // 顶部面板的第一行
        subRoot.add(subTop(), BorderLayout.SOUTH);  // 顶部面板的第二行
        subRoot.setBackground(ModernUI.BG);
        subRoot.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        //root设置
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
        ModernUI.window(this, root, "对局");
        pack();
        ModernUI.round(this);
        setResizable(false);
        setLocationRelativeTo(null);

        bp.addPropertyChangeListener("redTurn", e -> turn());
        turn();
        clearMoves();
    }

    public void setMoveStep(int idx, String s) {
        this.moveStep[idx] = s;
    }

    //info：统一按钮样式设置: 文字颜色、焦点虚线框、是否有背景、上下左右边距
    private void setButton(JButton jb, int fontSize, Color color, boolean isFocusPaint, boolean isBackFill, int top, int left, int bottom, int right) {
        jb.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, fontSize));
        jb.setForeground(color);
        jb.setFocusPainted(isFocusPaint);
        jb.setContentAreaFilled(isBackFill);
        jb.setOpaque(isBackFill);
        jb.setCursor(new Cursor(Cursor.HAND_CURSOR));
        jb.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
        jb.setAlignmentY(Component.CENTER_ALIGNMENT);
    }

    //info：走法记录面板渲染
    private JPanel historyPanel() {
        //右侧主面板
        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);

        //panel:走棋记录面板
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
        panel.setMinimumSize(new Dimension(0, 0));

        //chartBox：优势图主面板
        JPanel chartBox = new JPanel(new BorderLayout());
        chartBox.setMinimumSize(new Dimension(0, 0));
        chartBox.setPreferredSize(new Dimension(290, 0));
        chartBox.setBackground(ModernUI.PANEL);
        chartBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(75, 70, 72)),
                BorderFactory.createEmptyBorder(16, 15, 15, 15)));

        //head2:顶部文字
        JLabel head2 = new JLabel("优势线图");
        head2.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 18));
        head2.setForeground(CREAM);
        head2.setOpaque(false);
        head2.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        chartBox.add(head2, BorderLayout.NORTH);

        //chart：优势图本体
        Searcher.setChart(chart);
        ModernUI.scroll(chart);
        chart.setBorder(null);
        chart.setOpaque(true);
        chartBox.add(chart, BorderLayout.CENTER);

        //调整right内panel和chartBox的分配占比
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.gridx = 0;
        c.weightx = 1;
        c.gridy = 0;
        c.weighty = 0.65;
        right.add(panel, c);
        c.gridy = 1;
        c.weighty = 0.35;
        right.add(chartBox, c);
        return right;
    }

    public void addMove(String text) {
        moveCount++;
        moveModel.addElement(moveCount + ". " + text);
        moveCountLab.setText(moveCount + " 步");
        moveList.ensureIndexIsVisible(moveModel.getSize() - 1);
    }

    public void setSavedList(AccountStore.GameSave save) {
        //先还原优势曲线图
        for (int i = 1; i <= save.turns; i++) chart.addScore(save.scores[i]);
        //然后还原走法记录
        boolean isRed = true;
        for (int i = 1; i <= save.turns; i++) {
            String s = save.steps[i];
            setMoveStep(i, s);
            char moved = AccountStore.name(s.charAt(0));
            char ate = AccountStore.name(s.charAt(1));
            String side = isRed ? "红方" : "黑方";
            isRed = !isRed;
            int fr = (s.charAt(2) - '0' + 1);
            int fc = (s.charAt(3) - '0' + 1);
            int tr = (s.charAt(4) - '0' + 1);
            int tc = (s.charAt(5) - '0' + 1);
            String text = side + "  " + moved + "  (" + fr + "," + fc + ") → (" + tr + "," + tc + ")";
            if (ate != '无') text += "  吃" + ate;
            addMove(text);
        }
    }

    public String getRecordS() {
        String recordS = "";
        //先转译走法记录里面的走法
        for (int i = 1; i <= moveCount; i++) {
            recordS += moveStep[i];
            recordS += " ";
        }
        recordS += "\n";
        //再提取每一步的评估分值
        for (int i = 1; i <= moveCount; i++) {
            recordS += String.format("%d ", chart.getPoints(i));
        }
        recordS += "\n";
        return recordS;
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

    //修改DS回复文本
    public static void modifyReply(String s, boolean isThinking) {
        if (isThinking) dsReply.setBackground(new Color(96, 96, 96));
        else dsReply.setBackground(CREAM);
        dsReply.setText(s);
    }

    //info: 顶部按钮面板
    private JPanel top() {
        //顶部主面板
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(BorderFactory.createEmptyBorder(16, 10, 12, 10));
        //子面板
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.X_AXIS));

        //当前走棋方提示
        lab.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        lab.setForeground(CREAM);
        lab.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        lab.setPreferredSize(new Dimension(126, 29));//文字长短不跳动
        lab.setAlignmentY(Component.CENTER_ALIGNMENT);
        box.add(lab);
        box.add(Box.createHorizontalStrut(10));

        //当前双方身份
        playersLab.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        playersLab.setForeground(ModernUI.ACCENT);
        playersLab.setBorder(BorderFactory.createEmptyBorder(6, 2, 6, 2));

        //重新开始按钮
        setButton(btn, 13, CREAM, false, false, 5, 15, 5, 15);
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


        //重新请求按钮
        setButton(agentBtn, 13, CREAM, false, false, 5, 11, 5, 11);
        agentBtn.setVisible(false);
        agentBtn.addActionListener(e -> {
            if (agentAct != null) agentAct.run();
        });
        box.add(agentBtn);
        box.add(Box.createHorizontalStrut(8));

        //存档与读档
        JButton[] archiveButtons = {saveBtn, loadBtn};
        for (int i = 0; i < archiveButtons.length; i++) {
            JButton archive = archiveButtons[i];
            setButton(archive, 13, CREAM, false, false, 5, 11, 5, 11);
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

        //认输与和棋按钮
        String[] ns = {"认输", "和棋"};
        for (int i = 0; i < ns.length; i++) {
            final JButton bt = ModernUI.button(ns[i], false);
            final int k = i;
            setButton(bt, 13, CREAM, false, false, 5, 11, 5, 11);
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
        //主体面板：subRow
        JPanel subRow = new JPanel(new BorderLayout());
        subRow.setOpaque(false);
        subRow.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 44));

        //左右子面板，分别存储DS回复和配置按钮
        JPanel Rbox = new JPanel();
        JPanel Lbox = new JPanel();
        Rbox.setOpaque(false);
        Lbox.setOpaque(false);
        Rbox.setLayout(new BoxLayout(Rbox, BoxLayout.X_AXIS));
        Lbox.setLayout(new BoxLayout(Lbox, BoxLayout.X_AXIS));


        //1.DS头像（资源不在 classpath 时回退到源码目录，最后用占位图兜底）
        ImageIcon dsicon = loadDsIcon();
        Image scaled = dsicon.getImage().getScaledInstance(36, 36, Image.SCALE_SMOOTH);
        dsIcon = new JLabel(new ImageIcon(scaled));

        //2.DS回复文本框
        dsReply.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 18));
        dsReply.setFont(dsReply.getFont().deriveFont(Font.BOLD));
        dsReply.setBackground(CREAM);
        dsReply.setForeground(new Color(0, 50, 130));
        dsReply.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        dsReply.setAlignmentY(Component.CENTER_ALIGNMENT);

        //3.APIkey配置按钮
        setButton(setAPIkey, 13, CREAM, false, false, 5, 11, 5, 11);
        setAPIkey.setVisible(false);
        setAPIkey.addActionListener(e -> {
            if (APIkeyAct != null) APIkeyAct.run();
        });

        //4.人设配置按钮
        setButton(setCharacter, 13, CREAM, false, false, 5, 11, 5, 11);
        setCharacter.setVisible(false);
        setCharacter.addActionListener(e -> {
            if (CharAct != null) CharAct.run();
        });


        //统一添加所有元件
        Lbox.add(dsIcon, BorderLayout.WEST);
        Lbox.add(dsReply, BorderLayout.EAST);
        Rbox.add(setAPIkey);
        Rbox.add(Box.createHorizontalStrut(8));
        Rbox.add(setCharacter);
        Rbox.add(Box.createHorizontalStrut(8));
        subRow.add(Rbox, BorderLayout.EAST);
        subRow.add(Lbox, BorderLayout.WEST);

        return subRow;
    }

    //info: 加载DS头像；优先classpath，其次项目目录，最后程序化生成占位图
    private static ImageIcon loadDsIcon() {
        URL url = ChessFrame.class.getResource("/images/DSicon.png");
        if (url != null) {
            ImageIcon icon = new ImageIcon(url);
            if (icon.getIconWidth() > 0) return icon;
        }

        File[] candidates = {
                new File("src/main/resources/images/DSicon.png"),
                new File("resources/images/DSicon.png"),
                new File("images/DSicon.png")
        };
        for (File file : candidates) {
            if (file.isFile()) {
                ImageIcon icon = new ImageIcon(file.getAbsolutePath());
                if (icon.getIconWidth() > 0) return icon;
            }
        }

        return placeholderIcon();
    }

    //info: 资源缺失时的占位头像，避免 new ImageIcon(null) 抛 NPE
    private static ImageIcon placeholderIcon() {
        BufferedImage img = new BufferedImage(36, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(KC);
        g.fillOval(0, 0, 35, 35);
        g.setColor(CREAM);
        g.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 14));
        String text = "AI";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (36 - fm.stringWidth(text)) / 2, 23);
        g.dispose();
        return new ImageIcon(img);
    }

    void turn() {
        lab.setText(bp.status());
        if (bp.res != 0) lab.setBackground(GC);
        else if (bp.jr >= 0) lab.setBackground(JC);
        else lab.setBackground(bp.b.Redturn ? RC : KC);
        lab.repaint();
    }

    // 认输、和棋 执行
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

    //对战模式设置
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
        playersLab.setText("[红方] " + red + "  vs  [黑方] " + black);
    }

    public void setOnSave(Runnable r) {
        saveAct = r;
    }

    public void setOnLoad(Runnable r) {
        loadAct = r;
    }

    static final class RoundLabel extends JLabel {
        private static final long serialVersionUID = 1L;

        //圆角文字标签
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
