package edu.sustech.xiangqi;

import edu.sustech.xiangqi.controller.ChessController;
import edu.sustech.xiangqi.agent.DSplayer;
import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.search.Evaluate;
import edu.sustech.xiangqi.search.Searcher;
import edu.sustech.xiangqi.view.ChessFrame;
import edu.sustech.xiangqi.view.ModernUI;

import javax.swing.*;
import java.awt.*;

// 程序入口
public class Main {
    static final Color BG = new Color(31, 29, 32);
    static final Color CREAM = new Color(241, 237, 229);
    static final Color GOLD = new Color(197, 145, 77);
    //这里可以调整每个难度对应的搜索时间限制(下标从1开始)，并且至少保证搜索1024个节点
    static final int[] timeLimit = {0, 0, 10, 100, 400, 1000, 2500, 5000};

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> welcome());
    }

    static void welcome() {
        DSplayer.setAPIkey("sk-1145141919810");
        DSplayer.setCharacter("");
        JFrame f = new JFrame("请登录");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel p = new JPanel();
        p.setBackground(BG);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("中国象棋");
        title.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 36));
        title.setForeground(CREAM);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(Box.createVerticalStrut(56));
        p.add(title);
        p.add(Box.createVerticalStrut(32));
        JButton login = button("登录");
        JButton register = button("注册");
        JButton guest = button("游客模式");
        p.add(login);
        p.add(Box.createVerticalStrut(12));
        p.add(register);
        p.add(Box.createVerticalStrut(12));
        p.add(guest);
        login.addActionListener(e -> account(f, false));
        register.addActionListener(e -> account(f, true));
        guest.addActionListener(e -> {
            f.dispose();
            home(null);
        });
        ModernUI.window(f, p, "请登录");
        f.setSize(520, 390);
        ModernUI.round(f);
        f.setResizable(false);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    static void account(JFrame f, boolean signup) {
        JDialog d = new JDialog(f, signup ? "创建账户" : "账户登录", true);
        d.setUndecorated(true);
        JTextField name = new JTextField(18);
        JComboBox<String> accounts = new JComboBox<>(AccountStore.users().toArray(new String[0]));
        accounts.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        accounts.setForeground(CREAM);
        accounts.setBackground(ModernUI.BG);
        accounts.setFocusable(false);
        accounts.setBorder(BorderFactory.createLineBorder(new Color(112, 94, 72)));
        accounts.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                label.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
                label.setForeground(CREAM);
                label.setBackground(selected ? new Color(79, 69, 59) : ModernUI.PANEL);
                label.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
                return label;
            }
        });
        JPasswordField pass = new JPasswordField(18);
        JPasswordField again = new JPasswordField(18);
        JTextField[] fields = signup ? new JTextField[]{name, pass, again} : new JTextField[]{name, pass};
        for (int i = 0; i < fields.length; i++) {
            fields[i].setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
            fields[i].setBackground(ModernUI.BG);
            fields[i].setForeground(CREAM);
            fields[i].setCaretColor(CREAM);
            fields[i].setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(75, 70, 72)), BorderFactory.createEmptyBorder(5, 7, 5, 7)));
        }
        JPanel form = new JPanel(new GridLayout(signup ? 3 : 2, 2, 10, 12));
        form.setBackground(ModernUI.PANEL);
        form.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        JLabel n = accountLabel("用户名");
        JLabel pw = accountLabel("密码");
        form.add(n);
        form.add(signup ? name : accounts);
        form.add(pw);
        form.add(pass);
        if (signup) {
            form.add(accountLabel("确认密码"));
            form.add(again);
        }
        JLabel error = accountLabel(" ");
        error.setForeground(new Color(218, 112, 88));
        JButton ok = ModernUI.button(signup ? "创建并登录" : "登录", true);
        JButton cancel = ModernUI.button("返回", false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        actions.setOpaque(false);
        actions.add(ok);
        actions.add(cancel);
        JPanel root = ModernUI.dialogPanel(new BorderLayout(0, 14));
        JLabel title = accountLabel(signup ? "新建棋手账户" : "欢迎回来");
        title.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 20));
        JPanel titleBar = new JPanel(new BorderLayout());
        titleBar.setOpaque(false);
        JButton close = ModernUI.button("×", false);
        close.setPreferredSize(new Dimension(34, 30));
        close.addActionListener(e -> d.dispose());
        titleBar.add(title, BorderLayout.CENTER);
        titleBar.add(close, BorderLayout.EAST);
        root.add(titleBar, BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setOpaque(false);
        center.add(form, BorderLayout.CENTER);
        center.add(error, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);
        ok.addActionListener(e -> {
            char[] secret = pass.getPassword();
            if (signup && !java.util.Arrays.equals(secret, again.getPassword())) {
                error.setText("两次密码不一致");
                return;
            }
            String user = signup ? name.getText().trim() : (String) accounts.getSelectedItem();
            if (!signup && user == null) {
                error.setText("本机还没有账户，请先注册");
                return;
            }
            if (signup) {
                String message = AccountStore.register(name.getText(), secret);
                if (message != null) {
                    error.setText(message);
                    return;
                }
            } else if (!AccountStore.login(user, secret)) {
                error.setText("用户名或密码错误");
                return;
            }
            d.dispose();
            f.dispose();
            home(user);
        });
        cancel.addActionListener(e -> d.dispose());
        d.setContentPane(root);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.pack();
        d.setMinimumSize(new Dimension(400, signup ? 260 : 220));
        d.setResizable(false);
        ModernUI.round(d);
        d.setLocationRelativeTo(f);
        d.setVisible(true);
    }

    static JLabel accountLabel(String s) {
        JLabel l = new JLabel(s);
        l.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        l.setForeground(CREAM);
        return l;
    }

    static void home(String user) {
        JFrame f = new JFrame("中国象棋");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(BG);
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("中国象棋");
        title.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 40));
        title.setForeground(CREAM);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel sub = new JLabel(user == null ? "游客模式 (存档不可用)" : "当前账户 : " + user);
        sub.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 16));
        sub.setForeground(new Color(196, 161, 112));
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(title);
        box.add(Box.createVerticalStrut(8));
        box.add(sub);
        box.add(Box.createVerticalStrut(38));
        JButton pvp = button("双人对弈");
        JButton ai = button("人机对弈");
        JButton agent = button("与DeepSeek对弈");
        JComboBox<String> depth = new JComboBox<>(new String[]{"入门 · 难度 1", "简单 · 难度 2", "标准 · 难度 3", "挑战 · 难度 4", "高手 · 难度 5", "大师 · 难度 6", "巅峰 · 难度 7"});
        depth.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        depth.setForeground(CREAM);
        depth.setBackground(ModernUI.PANEL);
        depth.setFocusable(false);
        depth.setBorder(BorderFactory.createLineBorder(GOLD));
        depth.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                label.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
                label.setForeground(CREAM);
                label.setBackground(selected ? new Color(79, 69, 59) : ModernUI.PANEL);
                label.setBorder(BorderFactory.createEmptyBorder(5, 9, 5, 9));
                return label;
            }
        });
        depth.setMaximumSize(new Dimension(260, 38));
        depth.setToolTipText("搜索深度越高，电脑思考时间越长");
        depth.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(pvp);
        box.add(Box.createVerticalStrut(14));
        box.add(ai);
        box.add(Box.createVerticalStrut(12));
        box.add(depth);
        box.add(Box.createVerticalStrut(14));
        box.add(agent);
        box.add(Box.createVerticalStrut(28));
        JLabel note = new JLabel("红方先手");
        note.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        note.setForeground(new Color(151, 130, 105));
        note.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(note);
        JButton switchUser = button(user == null ? "返回账户入口" : "切换账户");
        box.add(Box.createVerticalStrut(14));
        box.add(switchUser);
        switchUser.addActionListener(e -> {
            f.dispose();
            welcome();
        });
        pvp.addActionListener(e -> {
            f.dispose();
            game(false, 2, false, user, f);
        });
        ai.addActionListener(e -> {
            f.dispose();
            game(true, depth.getSelectedIndex() + 1, false, user, f);
        });
        agent.addActionListener(e -> {
            if (!DSplayer.hasAPIkey()) {
                String key = ModernUI.password(f, "DeepSeek API Key", "输入 API Key 后开始对局。密钥只保存在本机。");
                if (key == null || key.trim().isEmpty()) return;
                DSplayer.setAPIkey(key.trim());
            }
            f.dispose();
            game(false, 2, true, user, f);
        });
        root.add(box);
        ModernUI.window(f, root, "中国象棋");
        f.setSize(620, 560);
        ModernUI.round(f);
        f.setResizable(false);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    static JButton button(String s) {
        JButton b = ModernUI.button(s, true);
        b.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 17));
        b.setBorder(BorderFactory.createEmptyBorder(12, 40, 12, 40));
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setMaximumSize(new Dimension(320, 50));
        return b;
    }

    static void game(boolean ai, int dep, boolean agent, JFrame f) {
        game(ai, dep, agent, null, f);
    }

    static void game(boolean ai, int dep, boolean agent, String user, JFrame f) {
        Board board = new Board();
        Evaluate evaluate = new Evaluate();
        Searcher searcher = new Searcher(board, evaluate);
        Searcher.setMaxDep(dep);
        Searcher.setMaxTime(timeLimit[dep]);
        ChessFrame frame = new ChessFrame(board);
        ChessController controller = new ChessController(board, frame.getBoardPanel(), searcher, frame);
        controller.setAI(ai);
        controller.setAgentMode(agent);
        frame.setAgentMode(agent);
        frame.setOnAgentRequest(controller::retryAgent);
        //配置APIkey和角色人设的方法
        frame.setOnAPIkey(() -> {
            String key = ModernUI.password(f, "DeepSeek API Key", "输入有效的DeepSeek API-Key 后即可正常进行对局");
            if (key == null || key.trim().isEmpty()) return;
            DSplayer.setAPIkey(key.trim());
        });
        frame.setOnChar(() -> {
            String key = ModernUI.inputText(f, "DeepSeek 对局人设", "输入你想要对战的AI人设", false, DSplayer.getCharacter());
            if (key == null || key.trim().isEmpty()) return;
            DSplayer.setCharacter(key.trim());
        });
        frame.setArchiveUser(user);
        String red = user == null ? "游客" : user;
        String black = agent ? "DeepSeek" : ai ? "搜索算法" : "本地玩家";
        frame.setPlayers(red, black);
        frame.clearMoves();
        controller.setOnMove(frame::addMove);
        controller.setOnClearMoves(frame::clearMoves);
        controller.setOnLoadedMoves(() -> frame.clearMoves("从存档载入："));
        frame.setOnSave(() -> controller.save(user));
        frame.setOnLoad(() -> controller.load(user));
        frame.getBoardPanel().addMouseListener(controller);
        frame.getBoardPanel().addMouseMotionListener(controller);
        frame.setOnRestart(controller::restart);
        frame.setOnClose(() -> {
            home(user);
        });
        frame.setVisible(true);
    }
}
