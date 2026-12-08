package edu.sustech.xiangqi.net;

import edu.sustech.xiangqi.view.ModernUI;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.function.Consumer;

public class LanLobby extends JDialog {
    private final String user;
    private final Consumer<LanMatch> onMatch;
    private final WifiInfo wifi;
    private final JLabel state;
    private final JTextField ipField;
    private volatile ServerSocket server;
    private volatile boolean closed;
    private volatile boolean completed;

    public LanLobby(Window owner, String user, Consumer<LanMatch> onMatch) {
        super(owner, "局域网对战", Dialog.ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.onMatch = onMatch;
        wifi = WifiInfo.read();
        state = new JLabel();
        ipField = new JTextField();
        build();
        if (user == null) setState("请先登录账户再使用局域网对战。", true);
        else if (wifi.allowed()) startServer();
        else if (WifiInfo.ALLOWED.contains(wifi.ssid)) setState("已连接支持的 Wi-Fi，但没有检测到本机 IPv4 地址。", true);
        else setState("仅支持 SUSTech-wifi-5G、SUSTech-wifi、SUSTech-802.1x。", true);
    }

    private void build() {
        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = ModernUI.dialogPanel(new BorderLayout(0, 16));
        JPanel title = new JPanel(new BorderLayout());
        title.setOpaque(false);
        JLabel heading = new JLabel("局域网对战");
        heading.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 20));
        heading.setForeground(ModernUI.TEXT);
        JButton close = ModernUI.button("×", false);
        close.setPreferredSize(new Dimension(38, 32));
        close.setBorder(BorderFactory.createEmptyBorder());
        close.addActionListener(e -> dispose());
        title.add(heading, BorderLayout.CENTER);
        title.add(close, BorderLayout.EAST);
        JPanel info = new JPanel(new GridLayout(3, 1, 0, 8));
        info.setOpaque(false);
        info.add(label("账户：" + user));
        info.add(label("Wi-Fi：" + (wifi.ssid == null ? "未检测到" : wifi.ssid)));
        info.add(label("本机 IP：" + (wifi.ip == null ? "未检测到" : wifi.ip) + "    端口：" + LanMatch.PORT));
        state.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        state.setForeground(ModernUI.MUTED);
        JPanel invite = new JPanel(new BorderLayout(10, 0));
        invite.setOpaque(false);
        ipField.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        ipField.setForeground(ModernUI.TEXT);
        ipField.setCaretColor(ModernUI.TEXT);
        ipField.setBackground(ModernUI.BG);
        ipField.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(75, 70, 72)), BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        ipField.setToolTipText("输入对方显示的本机 IP 地址");
        JButton inviteBtn = ModernUI.button("邀请对局", true);
        inviteBtn.addActionListener(e -> invite());
        invite.add(ipField, BorderLayout.CENTER);
        invite.add(inviteBtn, BorderLayout.EAST);
        inviteBtn.setEnabled(user != null && wifi.allowed());
        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);
        center.add(info, BorderLayout.NORTH);
        center.add(invite, BorderLayout.CENTER);
        center.add(state, BorderLayout.SOUTH);
        root.add(title, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        setContentPane(root);
        setSize(500, 280);
        setMinimumSize(getSize());
        ModernUI.round(this);
        setLocationRelativeTo(getOwner());
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        l.setForeground(ModernUI.TEXT);
        return l;
    }

    private void startServer() {
        setState("等待对方连接；对方需打开局域网对战窗口。", false);
        Thread thread = new Thread(() -> {
            try (ServerSocket listener = new ServerSocket()) {
                listener.setReuseAddress(true);
                listener.bind(new InetSocketAddress(LanMatch.PORT));
                server = listener;
                while (!closed && !completed) {
                    Socket socket = listener.accept();
                    handleInvite(socket);
                }
            } catch (IOException e) {
                if (!closed && !completed) setState("无法监听端口 " + LanMatch.PORT + "，请检查防火墙或端口占用。", true);
            }
        }, "xiangqi-lan-listener");
        thread.setDaemon(true);
        thread.start();
    }

    private void handleInvite(Socket socket) {
        try {
            socket.setSoTimeout(120000);
            BufferedReader in = LanMatch.reader(socket);
            PrintWriter out = LanMatch.writer(socket);
            String line = in.readLine();
            if (line == null || !line.matches("INVITE\\|[A-Za-z0-9_]{3,20}")) { socket.close(); return; }
            String remote = line.substring(line.indexOf('|') + 1);
            boolean[] accept = {false};
            SwingUtilities.invokeAndWait(() -> accept[0] = ModernUI.confirm(this, "对局邀请", remote + " 邀请你进行象棋对局，是否接受？"));
            if (closed || !accept[0]) {
                out.println("REJECT");
                socket.close();
                return;
            }
            out.println("ACCEPT|" + user);
            socket.setSoTimeout(0);
            LanMatch match = new LanMatch(socket, in, out, false, remote, user);
            finish(match);
        } catch (Exception e) {
            try { socket.close(); } catch (IOException ignored) { }
            if (!closed && !completed) setState("接收邀请失败，请让对方重新邀请。", true);
        }
    }

    private void invite() {
        String address = ipField.getText().trim();
        if (!address.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) { setState("请输入有效的 IPv4 地址。", true); return; }
        for (String part : address.split("\\.")) if (Integer.parseInt(part) > 255) { setState("请输入有效的 IPv4 地址。", true); return; }
        setState("正在连接 " + address + "…", false);
        new Thread(() -> {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(address, LanMatch.PORT), 6000);
                socket.setSoTimeout(30000);
                BufferedReader in = LanMatch.reader(socket);
                PrintWriter out = LanMatch.writer(socket);
                out.println("INVITE|" + user);
                String answer = in.readLine();
                if (answer == null || !answer.matches("ACCEPT\\|[A-Za-z0-9_]{3,20}")) {
                    socket.close();
                    if (!closed) setState("对方拒绝邀请或未响应。", true);
                    return;
                }
                String remote = answer.substring(answer.indexOf('|') + 1);
                socket.setSoTimeout(0);
                finish(new LanMatch(socket, in, out, true, user, remote));
            } catch (Exception e) {
                try { socket.close(); } catch (IOException ignored) { }
                if (!closed) setState("连接失败，请确认 IP、Wi-Fi 和防火墙设置。", true);
            }
        }, "xiangqi-lan-invite").start();
    }

    private void finish(LanMatch match) {
        SwingUtilities.invokeLater(() -> {
            if (closed || completed) { match.close(); return; }
            completed = true;
            dispose();
            onMatch.accept(match);
        });
    }

    private void setState(String text, boolean error) {
        SwingUtilities.invokeLater(() -> {
            state.setText(text);
            state.setForeground(error ? new Color(232, 139, 119) : ModernUI.MUTED);
        });
    }

    @Override
    public void dispose() {
        closed = true;
        ServerSocket s = server;
        if (s != null) try { s.close(); } catch (IOException e) { }
        super.dispose();
    }
}
