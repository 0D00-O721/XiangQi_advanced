package edu.sustech.xiangqi.net;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class LanMatch {
    public static final int PORT = 45321;
    private final Socket socket;
    private final BufferedReader input;
    private final PrintWriter output;
    private final boolean red;
    private final String redUser;
    private final String blackUser;
    private volatile boolean closed;

    public LanMatch(Socket socket, BufferedReader input, PrintWriter output, boolean red, String redUser, String blackUser) throws IOException {
        this.socket = socket;
        this.input = input;
        this.output = output;
        this.red = red;
        this.redUser = redUser;
        this.blackUser = blackUser;
        socket.setTcpNoDelay(true);
        socket.setKeepAlive(true);
    }

    public boolean isRed() { return red; }
    public String redUser() { return redUser; }
    public String blackUser() { return blackUser; }

    public void send(String message) throws IOException {
        if (closed) throw new IOException("连接已关闭");
        synchronized (output) {
            output.println(message);
            if (output.checkError()) throw new IOException("发送失败");
        }
    }

    public void listen(Consumer<String> onMessage, Runnable onClose) {
        Thread thread = new Thread(() -> {
            try {
                String line;
                while (!closed && (line = input.readLine()) != null) onMessage.accept(line);
            } catch (IOException e) {
            } finally {
                if (!closed) onClose.run();
            }
        }, "xiangqi-lan-reader");
        thread.setDaemon(true);
        thread.start();
    }

    public void close() {
        closed = true;
        try { socket.close(); } catch (IOException e) { }
    }

    public static BufferedReader reader(Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
    }

    public static PrintWriter writer(Socket socket) throws IOException {
        return new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }
}
